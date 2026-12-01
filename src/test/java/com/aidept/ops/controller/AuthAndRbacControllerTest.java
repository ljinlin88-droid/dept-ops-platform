package com.aidept.ops.controller;

import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.LoginAttemptService;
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

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

    @Autowired
    private LoginAttemptService loginAttemptService;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private SysUser bossUser;
    private SysUser adminUser;
    private SysUser staffUser;

    @BeforeEach
    void setUp() {
        loginAttemptService.clearAll();
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        bossUser = saveUser("boss", "BossPass#1", "事业部负责人", UserRole.BOSS, true, false);
        adminUser = saveUser("admin", "AdminPass#1", "运维管理员", UserRole.ADMIN, true, false);
        staffUser = saveUser("staff", "StaffPass#1", "研发员工", UserRole.STAFF, true, false);
    }

    @Test
    void testUnauthenticatedRequestsAreBlockedAndSecurityHeadersPresent() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/systems")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"未登录分类"}
                                """))
                .andExpect(status().isUnauthorized());

        // Unauthenticated root, index, and API docs HTML redirect directly to /login.html
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));
        mockMvc.perform(get("/index.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));
        mockMvc.perform(get("/api-docs.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html"));

        // Login page is accessible, sets clickjacking headers, and contains NO plaintext passwords or quick-fill buttons
        mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(content().string(not(containsString("Boss@2026"))))
                .andExpect(content().string(not(containsString("Admin@2026"))))
                .andExpect(content().string(not(containsString("Staff@2026"))))
                .andExpect(content().string(not(containsString("data-fill-pass"))));
    }

    @Test
    void testEncodedAndMatrixPathBypassBlockedForStaffAndAdmin() throws Exception {
        MockHttpSession staffSession = loginAs("staff", "StaffPass#1");
        MockHttpSession adminSession = loginAs("admin", "AdminPass#1");

        // Staff trying encoded / matrix / trailing-slash paths against /api/v1/users -> 403 or 404
        for (String path : new String[]{"/api/v1/%75sers", "/api/v1/users;x=1", "/api/v1/users/"}) {
            mockMvc.perform(get(URI.create(path)).session(staffSession))
                    .andExpect(status().is(anyOf(is(403), is(404))));
            mockMvc.perform(post(URI.create(path))
                            .session(staffSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"evil_boss","password":"EvilPass#1","displayName":"越权","role":"BOSS"}
                                    """))
                    .andExpect(status().is(anyOf(is(403), is(404))));
        }

        // Admin trying encoded / matrix / trailing-slash paths against /api/v1/users -> 403 or 404
        for (String path : new String[]{"/api/v1/%75sers", "/api/v1/users;x=1", "/api/v1/users/"}) {
            mockMvc.perform(get(URI.create(path)).session(adminSession))
                    .andExpect(status().is(anyOf(is(403), is(404))));
            mockMvc.perform(post(URI.create(path))
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"evil_boss2","password":"EvilPass#1","displayName":"越权","role":"BOSS"}
                                    """))
                    .andExpect(status().is(anyOf(is(403), is(404))));
        }

        // Staff trying encoded / matrix paths to write categories, systems, or files -> 403 or 404
        for (String catPath : new String[]{"/api/v1/%63ategories", "/api/v1/categories;x=1"}) {
            mockMvc.perform(post(URI.create(catPath))
                            .session(staffSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"越权分类","code":"EVIL"}
                                    """))
                    .andExpect(status().is(anyOf(is(403), is(404))));
            mockMvc.perform(put(URI.create(catPath + "/1"))
                            .session(staffSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"改名"}
                                    """))
                    .andExpect(status().is(anyOf(is(403), is(404))));
            mockMvc.perform(delete(URI.create(catPath + "/1")).session(staffSession))
                    .andExpect(status().is(anyOf(is(403), is(404))));
        }

        for (String sysPath : new String[]{"/api/v1/%73ystems", "/api/v1/systems;x=1"}) {
            mockMvc.perform(post(URI.create(sysPath))
                            .session(staffSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"categoryId":1,"name":"越权系统","description":"x","devOwner":"a","opsOwner":"b"}
                                    """))
                    .andExpect(status().is(anyOf(is(403), is(404))));
            mockMvc.perform(delete(URI.create(sysPath + "/1")).session(staffSession))
                    .andExpect(status().is(anyOf(is(403), is(404))));
        }

        MockMultipartFile dummy = new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
        for (String filePath : new String[]{"/api/v1/%66iles/upload", "/api/v1/files;x=1/upload"}) {
            mockMvc.perform(multipart(URI.create(filePath))
                            .file(dummy)
                            .param("bizType", "ARCHITECTURE")
                            .session(staffSession))
                    .andExpect(status().is(anyOf(is(403), is(404))));
        }
        mockMvc.perform(delete(URI.create("/api/v1/%66iles/1")).session(staffSession))
                .andExpect(status().is(anyOf(is(403), is(404))));

        // Ensure no unauthorized user or category was created
        assertThat(userRepository.existsByUsernameIgnoreCase("evil_boss")).isFalse();
        assertThat(userRepository.existsByUsernameIgnoreCase("evil_boss2")).isFalse();
        assertThat(categoryRepository.count()).isZero();
    }

    @Test
    void testStaffCanReadOnlyAndCannotWriteOrManageUsers() throws Exception {
        MockHttpSession staffSession = loginAs("staff", "StaffPass#1");

        mockMvc.perform(get("/api/v1/auth/me").session(staffSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("staff"))
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andExpect(jsonPath("$.data.canWriteBusiness").value(false))
                .andExpect(jsonPath("$.data.canManageUsers").value(false));

        mockMvc.perform(get("/index.html").session(staffSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/categories").session(staffSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/systems").session(staffSession)).andExpect(status().isOk());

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

        mockMvc.perform(get("/api/v1/users").session(staffSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void testAdminCanManageBusinessDataButCannotManageUsers() throws Exception {
        MockHttpSession adminSession = loginAs("admin", "AdminPass#1");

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
    void testBossUserManagementTokenVersionInvalidationAndSafetyGuards() throws Exception {
        MockHttpSession bossSession = loginAs("boss", "BossPass#1");
        MockHttpSession staffSession = loginAs("staff", "StaffPass#1");

        // Boss creates a new admin user (defaults to mustChangePassword = true)
        MvcResult createRes = mockMvc.perform(post("/api/v1/users")
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"ops_lead","password":"LeadPass#1","displayName":"运维主管","role":"ADMIN","enabled":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("ops_lead"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andReturn();
        long createdId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Boss disables staff, then IMMEDIATELY re-enables staff -> pre-disable session MUST STILL BE INVALID (401)!
        mockMvc.perform(put("/api/v1/users/" + staffUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"研发员工","role":"STAFF","enabled":false}
                                """))
                .andExpect(status().isOk());

        // While disabled, login returns unified 401 (NOT 403!) so password cannot be probed
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"staff","password":"StaffPass#1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("账号或密码错误"));

        mockMvc.perform(put("/api/v1/users/" + staffUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"研发员工","role":"STAFF","enabled":true}
                                """))
                .andExpect(status().isOk());

        // Old session from before disable must still be rejected due to tokenVersion mismatch
        mockMvc.perform(get("/api/v1/systems").session(staffSession))
                .andExpect(status().isUnauthorized());

        // Fresh login after re-enable works, then Boss resets password -> existing session immediately invalid!
        MockHttpSession freshStaffSession = loginAs("staff", "StaffPass#1");
        mockMvc.perform(put("/api/v1/users/" + staffUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"研发员工","role":"STAFF","enabled":true,"password":"ResetPass#2"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));

        mockMvc.perform(get("/api/v1/systems").session(freshStaffSession))
                .andExpect(status().isUnauthorized());

        // Boss cannot delete or demote self (last enabled BOSS) -> 409
        mockMvc.perform(delete("/api/v1/users/" + bossUser.getId()).session(bossSession))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/users/" + bossUser.getId())
                        .session(bossSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"降权测试","role":"ADMIN","enabled":true}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/users/" + createdId).session(bossSession))
                .andExpect(status().isOk());
        assertThat(userRepository.existsById(createdId)).isFalse();
    }

    @Test
    void testForcedFirstLoginPasswordChangeBlocksAllBusinessApisUntilChanged() throws Exception {
        saveUser("new_boss", "Initial#1234", "新老板", UserRole.BOSS, true, true);
        MockHttpSession session = loginAs("new_boss", "Initial#1234");

        // /me succeeds and reports mustChangePassword=true
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));

        // All business & admin & API docs endpoints are blocked with 403 until password is changed
        mockMvc.perform(get("/api/v1/systems").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/categories").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/v3/api-docs").session(session)).andExpect(status().isForbidden());

        // Changing to the same password is rejected (400)
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Initial#1234","newPassword":"Initial#1234"}
                                """))
                .andExpect(status().isBadRequest());

        // Changing to a new password unlocks all features on the rotated session
        MvcResult changeRes = mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Initial#1234","newPassword":"Updated#5678"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(false))
                .andReturn();
        MockHttpSession rotatedSession = (MockHttpSession) changeRes.getRequest().getSession(false);
        assertThat(rotatedSession).isNotNull();

        mockMvc.perform(get("/api/v1/systems").session(rotatedSession)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/users").session(rotatedSession)).andExpect(status().isOk());
    }

    @Test
    void testLoginLockoutAfterFiveConsecutiveFailuresAndUnifiedError() throws Exception {
        // Non-existent user returns same 401 message
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"nobody_here","password":"AnyPassword#1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("账号或密码错误"));

        // 5 consecutive failures on admin from same IP -> locked
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.99.0.5");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"admin","password":"WrongPassword"}
                                    """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("账号或密码错误"));
        }

        // 6th attempt even with CORRECT password -> 429 Too Many Requests
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.99.0.5");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"AdminPass#1"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(429));
    }

    @Test
    void testChangePasswordInvalidatesOtherSessionsAndLogoutWorks() throws Exception {
        MockHttpSession sessionA = loginAs("admin", "AdminPass#1");
        MockHttpSession sessionB = loginAs("admin", "AdminPass#1");

        // Wrong old password -> 400
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"WrongPassword","newPassword":"NewAdmin#2"}
                                """))
                .andExpect(status().isBadRequest());

        // Correct old password on sessionA -> sessionA rotated stays valid, sessionB immediately invalidated!
        MvcResult changeRes = mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"AdminPass#1","newPassword":"NewAdmin#2"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession rotatedA = (MockHttpSession) changeRes.getRequest().getSession(false);
        assertThat(rotatedA).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me").session(rotatedA)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").session(sessionB)).andExpect(status().isUnauthorized());

        // Logout invalidates session
        mockMvc.perform(post("/api/v1/auth/logout").session(rotatedA)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").session(rotatedA)).andExpect(status().isUnauthorized());

        // Old password rejected, new password works
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"AdminPass#1"}
                                """))
                .andExpect(status().isUnauthorized());

        MockHttpSession newSession = loginAs("admin", "NewAdmin#2");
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

    private SysUser saveUser(String username,
                             String rawPassword,
                             String displayName,
                             UserRole role,
                             boolean enabled,
                             boolean mustChangePassword) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(rawPassword));
        u.setDisplayName(displayName);
        u.setRole(role);
        u.setEnabled(enabled);
        u.setMustChangePassword(mustChangePassword);
        u.setTokenVersion(0L);
        return userRepository.save(u);
    }
}
