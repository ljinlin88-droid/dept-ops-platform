package com.aidept.ops.controller;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.config.StorageProperties;
import com.aidept.ops.entity.ManagedSystem;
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
import org.springframework.http.HttpHeaders;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SystemAttachmentRepository attachmentRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private StorageProperties storageProperties;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        session = TestAuthSupport.bossSession(userRepository, passwordEncoder);
    }

    @Test
    void testUploadPreviewRangeAndDownloadChineseFilename() throws Exception {
        byte[] payload = new byte[64];
        for (int i = 0; i < payload.length; i++) {
            payload[i] = (byte) (i + 1);
        }
        MockMultipartFile video = new MockMultipartFile(
                "file",
                "部门宣传片 2026.mp4",
                "video/mp4",
                payload
        );

        MvcResult uploadResult = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(video)
                        .param("bizType", "PROMO_VIDEO")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.originalName").value("部门宣传片 2026.mp4"))
                .andExpect(jsonPath("$.data.bizType").value("PROMO_VIDEO"))
                .andExpect(jsonPath("$.data.fileSize").value(64))
                .andReturn();

        JsonNode data = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).path("data");
        long id = data.path("id").asLong();

        SystemAttachment entity = attachmentRepository.findById(id).orElseThrow();
        Path storedFile = Path.of(storageProperties.getUploadDir()).toAbsolutePath().normalize()
                .resolve(entity.getStoredPath()).normalize();
        assertThat(Files.exists(storedFile)).isTrue();

        // Preview with HTTP Range header -> 206 Partial Content
        MvcResult rangeResult = mockMvc.perform(get("/api/v1/files/" + id + "/preview")
                        .session(session)
                        .header(HttpHeaders.RANGE, "bytes=0-15"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-15/64"))
                .andReturn();
        assertThat(rangeResult.getResponse().getContentAsByteArray()).hasSize(16);

        // Download preserves UTF-8 Chinese filename
        MvcResult downloadResult = mockMvc.perform(get("/api/v1/files/" + id + "/download").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String disposition = downloadResult.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).contains("attachment");
        assertThat(disposition).contains("UTF-8''");
        assertThat(downloadResult.getResponse().getContentAsByteArray()).isEqualTo(payload);

        // Delete cleans up DB and disk
        mockMvc.perform(delete("/api/v1/files/" + id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        assertThat(attachmentRepository.existsById(id)).isFalse();
        assertThat(Files.exists(storedFile)).isFalse();
    }

    @Test
    void testRejectDisallowedExtensionAndEmptyFile() throws Exception {
        MockMultipartFile shellScript = new MockMultipartFile(
                "file", "hack.sh", "text/plain", "#!/bin/sh\necho hi".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(shellScript)
                        .param("bizType", "PPT")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        MockMultipartFile emptyImg = new MockMultipartFile(
                "file", "arch.png", "image/png", new byte[0]
        );
        mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(emptyImg)
                        .param("bizType", "ARCHITECTURE")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void testSanitizePathTraversalFilename() throws Exception {
        MockMultipartFile img = new MockMultipartFile(
                "file",
                "../../etc/架构图.png",
                "image/png",
                "PNGDATA".getBytes(StandardCharsets.UTF_8)
        );
        MvcResult result = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(img)
                        .param("bizType", "ARCHITECTURE")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.originalName").value("架构图.png"))
                .andReturn();

        long id = objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
        SystemAttachment entity = attachmentRepository.findById(id).orElseThrow();
        Path root = Path.of(storageProperties.getUploadDir()).toAbsolutePath().normalize();
        Path resolved = root.resolve(entity.getStoredPath()).normalize();
        assertThat(resolved.startsWith(root)).isTrue();
        assertThat(entity.getStoredPath()).doesNotContain("..");

        mockMvc.perform(delete("/api/v1/files/" + id).session(session)).andExpect(status().isOk());
    }

    @Test
    void testMalformedRangeReturns416AndMissingFilePartReturns400() throws Exception {
        MockMultipartFile video = new MockMultipartFile("file", "clip.mp4", "video/mp4", new byte[]{1, 2, 3, 4});
        MvcResult res = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(video)
                        .param("bizType", "PROMO_VIDEO")
                        .session(session))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/files/" + id + "/preview")
                        .session(session)
                        .header(HttpHeaders.RANGE, "bytes=abc-"))
                .andExpect(status().isRequestedRangeNotSatisfiable());

        mockMvc.perform(multipart("/api/v1/files/upload")
                        .param("bizType", "PPT")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(delete("/api/v1/files/" + id).session(session)).andExpect(status().isOk());
    }

    @Test
    void testRejectDeletingAttachmentAlreadyBoundToSystem() throws Exception {
        SystemCategory cat = new SystemCategory();
        cat.setName("测试分类");
        cat.setCode("TEST_CAT_FILE");
        cat = categoryRepository.save(cat);

        ManagedSystem sys = new ManagedSystem();
        sys.setCategory(cat);
        sys.setSystemCode("SYS-BOUND-1");
        sys.setName("已绑定附件系统");
        sys.setStatus(SystemStatus.RUNNING);
        sys.setDescription("测试保护已绑定附件");
        sys.setPromoVideoType(PromoVideoType.UPLOAD);
        sys.setDevOwner("开发");
        sys.setOpsOwner("运维");
        sys = systemRepository.save(sys);

        MockMultipartFile video = new MockMultipartFile("file", "bound.mp4", "video/mp4", new byte[]{1, 2, 3, 4});
        MvcResult res = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(video)
                        .param("bizType", "PROMO_VIDEO")
                        .session(session))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        SystemAttachment att = attachmentRepository.findById(id).orElseThrow();
        att.setSystem(sys);
        attachmentRepository.saveAndFlush(att);

        mockMvc.perform(delete("/api/v1/files/" + id).session(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));

        assertThat(attachmentRepository.existsById(id)).isTrue();
    }
}
