package com.aidept.ops.controller;

import com.aidept.ops.config.StorageProperties;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.entity.SystemCategory;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemAttachmentRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ManagedSystemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    @Autowired
    private SystemAttachmentRepository attachmentRepository;

    @Autowired
    private StorageProperties storageProperties;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private SystemCategory category;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        systemRepository.deleteAll();
        categoryRepository.deleteAll();

        SystemCategory cat = new SystemCategory();
        cat.setName("大模型与智能体");
        cat.setCode("LLM_AGENT");
        cat.setSortOrder(10);
        category = categoryRepository.save(cat);
        session = TestAuthSupport.bossSession(userRepository, passwordEncoder);
    }

    @Test
    void testFullCrudLifecycleWithAttachmentsAndDeployments() throws Exception {
        long videoId = uploadFile("demo.mp4", "video/mp4", "VIDEO_BYTES", "PROMO_VIDEO");
        long pptId = uploadFile("汇报材料.pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "PPT_BYTES", "PPT");
        long archId = uploadFile("系统架构.svg", "image/svg+xml", "<svg/>", "ARCHITECTURE");

        Path videoPath = resolvePath(videoId);
        Path pptPath = resolvePath(pptId);
        Path archPath = resolvePath(archId);
        assertThat(Files.exists(videoPath)).isTrue();
        assertThat(Files.exists(pptPath)).isTrue();
        assertThat(Files.exists(archPath)).isTrue();

        String createPayload = """
                {
                  "categoryId": %d,
                  "systemCode": "AI-RAG-01",
                  "name": "企业级知识库问答平台",
                  "status": "RUNNING",
                  "summary": "部门文档向量检索与智能问答",
                  "description": "支持文档解析、切片索引、混合检索与多模型切换。",
                  "promoVideoType": "UPLOAD",
                  "promoVideoFileId": %d,
                  "pptFileIds": [%d],
                  "architectureFileIds": [%d],
                  "devOwner": "张明",
                  "devOwnerContact": "zhangming@aidept.local",
                  "opsOwner": "李华",
                  "opsOwnerContact": "lihua@aidept.local",
                  "accessUrl": "https://rag.aidept.local",
                  "repoUrl": "https://git.aidept.local/ai/rag",
                  "deployments": [
                    {
                      "envName": "生产环境",
                      "serverIp": "10.20.1.10",
                      "serverPort": "8080",
                      "serverSpec": "16C 64G / 2xA100",
                      "deployPath": "/opt/apps/rag-prod",
                      "startCommand": "docker compose up -d",
                      "deployNotes": "日志位于 /var/log/rag",
                      "sortOrder": 1
                    },
                    {
                      "envName": "测试环境",
                      "serverIp": "10.20.2.20",
                      "serverPort": "8080",
                      "serverSpec": "8C 32G / 1xL40S",
                      "deployPath": "/opt/apps/rag-test",
                      "startCommand": "systemctl restart rag-test",
                      "sortOrder": 2
                    }
                  ]
                }
                """.formatted(category.getId(), videoId, pptId, archId);

        MvcResult createRes = mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("企业级知识库问答平台"))
                .andExpect(jsonPath("$.data.deployments.length()").value(2))
                .andExpect(jsonPath("$.data.promoVideoFile.id").value(videoId))
                .andExpect(jsonPath("$.data.pptFiles.length()").value(1))
                .andExpect(jsonPath("$.data.architectureFiles.length()").value(1))
                .andReturn();

        long sysId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Search by child deployment IP -> distinct single result
        mockMvc.perform(get("/api/v1/systems").session(session).param("keyword", "10.20.2.20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(sysId))
                .andExpect(jsonPath("$.data[0].serverCount").value(2))
                .andExpect(jsonPath("$.data[0].hasVideo").value(true))
                .andExpect(jsonPath("$.data[0].pptCount").value(1))
                .andExpect(jsonPath("$.data[0].architectureCount").value(1));

        // Search by name with 2 deployments -> must still be 1 distinct result
        mockMvc.perform(get("/api/v1/systems").session(session)
                        .param("categoryId", String.valueOf(category.getId()))
                        .param("status", "RUNNING")
                        .param("keyword", "知识库"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // Update: switch video UPLOAD -> LINK and remove PPT; keep architecture diagram
        String updatePayload = """
                {
                  "categoryId": %d,
                  "systemCode": "AI-RAG-01",
                  "name": "企业级知识库问答平台 v2",
                  "status": "MAINTENANCE",
                  "summary": "升级版知识库平台",
                  "description": "升级混合召回与权限治理能力。",
                  "promoVideoType": "LINK",
                  "promoVideoUrl": "https://intranet.aidept.local/videos/rag-v2.mp4",
                  "pptFileIds": [],
                  "architectureFileIds": [%d],
                  "devOwner": "张明",
                  "opsOwner": "李华",
                  "deployments": [
                    {
                      "envName": "生产环境",
                      "serverIp": "10.20.1.10",
                      "serverPort": "8080",
                      "serverSpec": "32C 128G / 4xA100",
                      "deployPath": "/opt/apps/rag-prod",
                      "startCommand": "docker compose up -d",
                      "sortOrder": 1
                    }
                  ]
                }
                """.formatted(category.getId(), archId);

        mockMvc.perform(put("/api/v1/systems/" + sysId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("企业级知识库问答平台 v2"))
                .andExpect(jsonPath("$.data.promoVideoType").value("LINK"))
                .andExpect(jsonPath("$.data.promoVideoUrl").value("https://intranet.aidept.local/videos/rag-v2.mp4"))
                .andExpect(jsonPath("$.data.promoVideoFile").isEmpty())
                .andExpect(jsonPath("$.data.pptFiles.length()").value(0))
                .andExpect(jsonPath("$.data.architectureFiles.length()").value(1))
                .andExpect(jsonPath("$.data.deployments.length()").value(1));

        // Old video & removed PPT disk files must be deleted; architecture diagram remains
        assertThat(Files.exists(videoPath)).isFalse();
        assertThat(Files.exists(pptPath)).isFalse();
        assertThat(Files.exists(archPath)).isTrue();

        // Delete system -> remaining architecture file must also be removed from disk
        mockMvc.perform(delete("/api/v1/systems/" + sysId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/systems/" + sysId).session(session))
                .andExpect(status().isNotFound());
        assertThat(Files.exists(archPath)).isFalse();
    }

    @Test
    void testRejectUnsafePromoVideoUrlReturns400() throws Exception {
        String badPayload = """
                {
                  "categoryId": %d,
                  "name": "非法外链测试系统",
                  "description": "测试拒绝 javascript 协议",
                  "promoVideoType": "LINK",
                  "promoVideoUrl": "javascript:alert(1)",
                  "devOwner": "开发A",
                  "opsOwner": "运维B",
                  "deployments": []
                }
                """.formatted(category.getId());

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // Hostless URL and null deployment element must both return 400 (not 500)
        String hostlessAndNullDeploy = """
                {
                  "categoryId": %d,
                  "name": "非法主机名与空节点测试",
                  "description": "测试URL与数组元素校验",
                  "promoVideoType": "LINK",
                  "promoVideoUrl": "https://",
                  "devOwner": "开发A",
                  "opsOwner": "运维B",
                  "deployments": [null]
                }
                """.formatted(category.getId());

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hostlessAndNullDeploy))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void testRejectMismatchedBizTypeOrCrossSystemAttachment() throws Exception {
        long pptId = uploadFile("deck.pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "PPT", "PPT");
        long archId = uploadFile("diagram.svg", "image/svg+xml", "<svg/>", "ARCHITECTURE");

        // Mismatched bizType: passing PPT id inside architectureFileIds -> 400
        String mismatchPayload = """
                {
                  "categoryId": %d,
                  "name": "错位附件测试",
                  "description": "测试类型校验",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d],
                  "devOwner": "开发A",
                  "opsOwner": "运维B",
                  "deployments": []
                }
                """.formatted(category.getId(), pptId);

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mismatchPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // Bind archId to System A
        String sysAPayload = """
                {
                  "categoryId": %d,
                  "name": "系统A",
                  "description": "绑定架构图",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d],
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": []
                }
                """.formatted(category.getId(), archId);

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sysAPayload))
                .andExpect(status().isCreated());

        // Attempt to reuse archId on System B -> 409 Conflict
        String sysBPayload = """
                {
                  "categoryId": %d,
                  "name": "系统B",
                  "description": "尝试盗用系统A附件",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d],
                  "devOwner": "开发B",
                  "opsOwner": "运维B",
                  "deployments": []
                }
                """.formatted(category.getId(), archId);

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sysBPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void testOptimisticLockConflictReturns409AndProtectsConcurrentAttachments() throws Exception {
        long arch1Id = uploadFile("arch1.svg", "image/svg+xml", "<svg id='1'/>", "ARCHITECTURE");

        String createPayload = """
                {
                  "categoryId": %d,
                  "name": "并发编辑测试系统",
                  "description": "初始描述",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d],
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": []
                }
                """.formatted(category.getId(), arch1Id);

        MvcResult createRes = mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.version").value(0))
                .andReturn();
        long sysId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Editor A adds arch2 using version 0 -> succeeds and bumps version to 1
        long arch2Id = uploadFile("arch2.svg", "image/svg+xml", "<svg id='2'/>", "ARCHITECTURE");
        Path arch2Path = resolvePath(arch2Id);
        String updateByA = """
                {
                  "categoryId": %d,
                  "name": "并发编辑测试系统-A修改",
                  "description": "A上传了新架构图",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d, %d],
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": [],
                  "version": 0
                }
                """.formatted(category.getId(), arch1Id, arch2Id);

        mockMvc.perform(put("/api/v1/systems/" + sysId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateByA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.architectureFiles.length()").value(2));

        // Editor B saves with stale version 0 (missing arch2) -> 409 Conflict; arch2 must NOT be deleted!
        String staleUpdateByB = """
                {
                  "categoryId": %d,
                  "name": "并发编辑测试系统-B旧版本覆盖",
                  "description": "B试图覆盖",
                  "promoVideoType": "NONE",
                  "architectureFileIds": [%d],
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": [],
                  "version": 0
                }
                """.formatted(category.getId(), arch1Id);

        mockMvc.perform(put("/api/v1/systems/" + sysId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleUpdateByB))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value("内容已被他人修改，请刷新后再改"));

        assertThat(Files.exists(arch2Path)).isTrue();
        mockMvc.perform(get("/api/v1/systems/" + sysId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.architectureFiles.length()").value(2));
    }

    @Test
    void testOversizedDescriptionAndDeployNotesRejectedWith400() throws Exception {
        String tooLongDesc = "述".repeat(20001);
        String badDescPayload = """
                {
                  "categoryId": %d,
                  "name": "超长描述测试",
                  "description": "%s",
                  "promoVideoType": "NONE",
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": []
                }
                """.formatted(category.getId(), tooLongDesc);

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badDescPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        String tooLongNotes = "注".repeat(10001);
        String badNotesPayload = """
                {
                  "categoryId": %d,
                  "name": "超长部署说明测试",
                  "description": "正常描述",
                  "promoVideoType": "NONE",
                  "devOwner": "开发A",
                  "opsOwner": "运维A",
                  "deployments": [{
                    "envName": "生产环境",
                    "serverIp": "10.0.0.1",
                    "serverSpec": "8C 16G",
                    "deployPath": "/opt/app",
                    "startCommand": "java -jar app.jar",
                    "deployNotes": "%s"
                  }]
                }
                """.formatted(category.getId(), tooLongNotes);

        mockMvc.perform(post("/api/v1/systems").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badNotesPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    private long uploadFile(String name, String contentType, String content, String bizType) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name, contentType, content.getBytes(StandardCharsets.UTF_8));
        MvcResult res = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(file)
                        .param("bizType", bizType)
                        .session(session))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("id").asLong();
    }

    private Path resolvePath(long attachmentId) {
        SystemAttachment entity = attachmentRepository.findById(attachmentId).orElseThrow();
        return Path.of(storageProperties.getUploadDir()).toAbsolutePath().normalize()
                .resolve(entity.getStoredPath()).normalize();
    }
}
