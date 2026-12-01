package com.aidept.ops.controller;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.SystemCategory;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        session = TestAuthSupport.bossSession(userRepository, passwordEncoder);
    }

    @Test
    void testCreateListUpdateDeleteCategory() throws Exception {
        String body1 = """
                {"name":"内部效能工具","code":"INTERNAL_TOOLS","description":"研发与运维辅助系统","sortOrder":20}
                """;
        MvcResult create1 = mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("内部效能工具"))
                .andReturn();

        JsonNode created1 = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data");
        long id1 = created1.path("id").asLong();

        // Create second category with smaller sortOrder and omitted code (auto-generated)
        String body2 = """
                {"name":"大模型与智能体","description":"LLM与智能体平台","sortOrder":10}
                """;
        mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").isNotEmpty());

        // GET should return sorted by sortOrder ASC: [大模型与智能体, 内部效能工具]
        mockMvc.perform(get("/api/v1/categories").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("大模型与智能体"))
                .andExpect(jsonPath("$.data[0].systemCount").value(0))
                .andExpect(jsonPath("$.data[1].name").value("内部效能工具"));

        // PUT update
        String updateBody = """
                {"name":"内部运维工具","code":"INTERNAL_TOOLS","description":"更新描述","sortOrder":5}
                """;
        mockMvc.perform(put("/api/v1/categories/" + id1).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("内部运维工具"))
                .andExpect(jsonPath("$.data.sortOrder").value(5));

        // DELETE empty category
        mockMvc.perform(delete("/api/v1/categories/" + id1).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        assertThat(categoryRepository.existsById(id1)).isFalse();
    }

    @Test
    void testDuplicateNameOrCodeReturns409() throws Exception {
        String body = """
                {"name":"视觉与算法服务","code":"CV_ALGO","sortOrder":10}
                """;
        mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        // Same name
        mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"视觉与算法服务","code":"CV_ALGO_2","sortOrder":20}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        // Same code
        mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"其他算法服务","code":"CV_ALGO","sortOrder":30}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void testBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"   ","code":"BLANK_CAT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void testDeleteNonEmptyCategoryReturns409() throws Exception {
        SystemCategory category = new SystemCategory();
        category.setName("数据与知识平台");
        category.setCode("DATA_PLATFORM");
        category.setSortOrder(10);
        category = categoryRepository.save(category);

        ManagedSystem sys = new ManagedSystem();
        sys.setCategory(category);
        sys.setSystemCode("DATA-01");
        sys.setName("AI数据治理平台");
        sys.setStatus(SystemStatus.RUNNING);
        sys.setDescription("数据治理系统");
        sys.setPromoVideoType(PromoVideoType.NONE);
        sys.setDevOwner("王五");
        sys.setOpsOwner("赵六");
        systemRepository.save(sys);

        mockMvc.perform(get("/api/v1/categories").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].systemCount").value(1));

        mockMvc.perform(delete("/api/v1/categories/" + category.getId()).session(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        assertThat(categoryRepository.existsById(category.getId())).isTrue();
    }
}
