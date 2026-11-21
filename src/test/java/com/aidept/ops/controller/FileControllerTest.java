package com.aidept.ops.controller;

import com.aidept.ops.config.StorageProperties;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.repository.SystemAttachmentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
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
    private StorageProperties storageProperties;

    @BeforeEach
    void setUp() {
        attachmentRepository.deleteAll();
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
                        .param("bizType", "PROMO_VIDEO"))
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
                        .header(HttpHeaders.RANGE, "bytes=0-15"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-15/64"))
                .andReturn();
        assertThat(rangeResult.getResponse().getContentAsByteArray()).hasSize(16);

        // Download preserves UTF-8 Chinese filename
        MvcResult downloadResult = mockMvc.perform(get("/api/v1/files/" + id + "/download"))
                .andExpect(status().isOk())
                .andReturn();
        String disposition = downloadResult.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).contains("attachment");
        assertThat(disposition).contains("UTF-8''");
        assertThat(downloadResult.getResponse().getContentAsByteArray()).isEqualTo(payload);

        // Delete cleans up DB and disk
        mockMvc.perform(delete("/api/v1/files/" + id))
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
                        .param("bizType", "PPT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        MockMultipartFile emptyImg = new MockMultipartFile(
                "file", "arch.png", "image/png", new byte[0]
        );
        mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(emptyImg)
                        .param("bizType", "ARCHITECTURE"))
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
                        .param("bizType", "ARCHITECTURE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.originalName").value("架构图.png"))
                .andReturn();

        long id = objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
        SystemAttachment entity = attachmentRepository.findById(id).orElseThrow();
        Path root = Path.of(storageProperties.getUploadDir()).toAbsolutePath().normalize();
        Path resolved = root.resolve(entity.getStoredPath()).normalize();
        assertThat(resolved.startsWith(root)).isTrue();
        assertThat(entity.getStoredPath()).doesNotContain("..");

        mockMvc.perform(delete("/api/v1/files/" + id)).andExpect(status().isOk());
    }
}
