package com.aidept.ops.controller;

import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndRbacControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private SysUser bossUser;
    private SysUser adminUser;
    private SysUser staffUser;

    @BeforeEach
    void setUp() {
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        bossUser = saveUser("boss", "Boss@2026", "事业部负责人", UserRole.BOSS, true);
        adminUser = saveUser("admin", "Admin@2026", "运维管理员", UserRole.ADMIN, true);
        staffUser = saveUser("staff", "Staff@2026", "研发员工", UserRole.STAFF, true);
    }

    @Test
    void testUnauthenticatedRequestsAreBlockedWith401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/systems")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"未登录分类"}
                                """))
                .andExpect(status().isUnauthorized());

        // Unauthenticated root & index page redirect directly to /login.html on the server side
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));
        mockMvc.perform(get("/index.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));

        // Login page & OpenAPI docs remain publicly accessible
        mockMvc.perform(get("/login.html")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void testStaffCanReadOnlyAndCannotWriteOrManageUsers() throws Exception {
        MockHttpSession staffSession = loginAs("staff", "Staff@2026");

        mockMvc.perform(get("/api/v1/auth/me").session(staffSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("staff"))
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andExpect(jsonPath("$.data.canWriteBusiness").value(false))
                .andExpect(jsonPath("$.data.canManageUsers").value(false));

        // Authenticated user can access index page directly
        mockMvc.perform(get("/index.html").session(staffSession)).andExpect(status().isOk());

        // Read allowed
        mockMvc.perform(get("/api/v1/categories").session(staffSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/systems").session(staffSession)).andExpect(status().isOk());

        // Write forbidden (403)
        mockMvc.perform(post("/api/v1/categories")
                        .session(staffSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"员工越权分类"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        MockMultipartFile dummy = new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
        mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(dummy)
                        .param("bizType", "ARCHITECTURE")
                        .session(staffSession))
                .andExpect(status().isForbidden());

        // User management forbidden (403)
        mockMvc.perform(get("/api/v1/users").session(staffSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void testAdminCanManageBusinessDataButCannotManageUsers() throws Exception {
        MockHttpSession adminSession = loginAs("admin", "Admin@2026");

        mockMvc.perform(post("/api/v1/categories")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"管理员新建分类","code":"ADMIN_CAT"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("管理员新建分类"));

        mockMvc.perform(get("/api/v1/users").session(adminSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/users")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"hacker","password":"Password1","displayName":"越权","role":"STAFF"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void testBossCanManageUsersWithSafetyGuardsAndImmediateDisableEnforcement() throws Exception {
        MockHttpSession bossSession = loginAs("boss", "Boss@2026");
        MockHttpSession staffSession = loginAs("staff", "Staff@2026");

        // Boss creates a new admin user
        MvcResult createRes = mockMvc.perform(post("/api/v1/users")
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"ops_lead","password":"Lead@2026","displayName":"运维主管","role":"ADMIN","enabled":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("ops_lead"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andReturn();
        long createdId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Boss disables staff -> staff's ALREADY-OPEN session immediately fails with 401/403
        mockMvc.perform(put("/api/v1/users/" + staffUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"研发员工","role":"STAFF","enabled":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(get("/api/v1/systems").session(staffSession))
                .andExpect(status().isUnauthorized());

        // Disabled user cannot log in again
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"staff","password":"Staff@2026"}
                                """))
                .andExpect(status().isForbidden());

        // Boss cannot disable or demote self (last enabled BOSS) -> 409
        mockMvc.perform(delete("/api/v1/users/" + bossUser.getId()).session(bossSession))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/users/" + bossUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"降权测试","role":"ADMIN","enabled":true}
                                """))
                .andExpect(status().isConflict());

        // Boss deletes created user
        mockMvc.perform(delete("/api/v1/users/" + createdId).session(bossSession))
                .andExpect(status().isOk());
        assertThat(userRepository.existsById(createdId)).isFalse();
    }

    @Test
    void testChangePasswordAndLogoutFlow() throws Exception {
        MockHttpSession session = loginAs("admin", "Admin@2026");

        // Wrong old password -> 400
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"WrongPassword","newPassword":"NewAdmin@2026"}
                                """))
                .andExpect(status().isBadRequest());

        // Correct old password -> 200
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Admin@2026","newPassword":"NewAdmin@2026"}
                                """))
                .andExpect(status().isOk());

        // Logout invalidates session
        mockMvc.perform(post("/api/v1/auth/logout").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized());

        // New password works, old password rejected
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"Admin@2026"}
                                """))
                .andExpect(status().isUnauthorized());

        MockHttpSession newSession = loginAs("admin", "NewAdmin@2026");
        mockMvc.perform(get("/api/v1/auth/me").session(newSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"));
    }

    private MockHttpSession loginAs(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(root.path("data").path("username").asText()).isEqualTo(username);
        return session;
    }

    private SysUser saveUser(String username, String rawPassword, String displayName, UserRole role, boolean enabled) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(rawPassword));
        u.setDisplayName(displayName);
        u.setRole(role);
        u.setEnabled(enabled);
        return userRepository.save(u);
    }
}
