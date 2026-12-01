package com.aidept.ops.config;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemAttachmentRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SeedDataInitializerTest {

    @Autowired
    private SeedDataInitializer seedDataInitializer;

    @Autowired
    private SystemCategoryRepository categoryRepository;

    @Autowired
    private ManagedSystemRepository systemRepository;

    @Autowired
    private SystemAttachmentRepository attachmentRepository;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @BeforeEach
    void cleanDb() {
        List<SystemAttachment> existing = attachmentRepository.findAll();
        fileStorageService.deleteAttachments(existing);
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void testSeedPopulatesDemoDataWithVideoTwoPptsAndNoDeadLinks() throws Exception {
        seedDataInitializer.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(categoryRepository.count()).isEqualTo(4);
        assertThat(systemRepository.count()).isEqualTo(4);

        List<ManagedSystem> systems = systemRepository.findAll();
        for (ManagedSystem sys : systems) {
            assertThat(sys.getPromoVideoType()).isEqualTo(PromoVideoType.UPLOAD);
            assertThat(sys.getPromoVideoUrl()).isNull();
            assertThat(sys.getAccessUrl()).isNull();
            assertThat(sys.getRepoUrl()).isNull();

            List<SystemAttachment> atts = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(sys.getId());
            List<SystemAttachment> videos = atts.stream()
                    .filter(a -> a.getBizType() == AttachmentBizType.PROMO_VIDEO).toList();
            List<SystemAttachment> ppts = atts.stream()
                    .filter(a -> a.getBizType() == AttachmentBizType.PPT).toList();
            List<SystemAttachment> archs = atts.stream()
                    .filter(a -> a.getBizType() == AttachmentBizType.ARCHITECTURE).toList();

            assertThat(videos).hasSize(1);
            assertThat(ppts).hasSize(2);
            assertThat(archs).hasSizeGreaterThanOrEqualTo(1);

            // Verify MP4 container signature ("ftyp" at offset 4)
            byte[] videoBytes = Files.readAllBytes(fileStorageService.resolveFilePath(videos.get(0)));
            assertThat(videoBytes.length).isGreaterThan(1024);
            assertThat(new String(videoBytes, 4, 4, StandardCharsets.US_ASCII)).isEqualTo("ftyp");

            // Verify both PPTX files are valid ZIP archives ("PK")
            for (SystemAttachment ppt : ppts) {
                byte[] pptBytes = Files.readAllBytes(fileStorageService.resolveFilePath(ppt));
                assertThat(pptBytes.length).isGreaterThan(200);
                assertThat(pptBytes[0]).isEqualTo((byte) 'P');
                assertThat(pptBytes[1]).isEqualTo((byte) 'K');
            }

            for (SystemAttachment att : atts) {
                Path file = fileStorageService.resolveFilePath(att);
                assertThat(Files.exists(file)).isTrue();
                assertThat(file.toFile().length()).isGreaterThan(0L);
            }
        }

        // Calling seedIfEmpty again must be idempotent
        seedDataInitializer.seedIfEmpty();
        assertThat(categoryRepository.count()).isEqualTo(4);
        assertThat(systemRepository.count()).isEqualTo(4);
    }
}
