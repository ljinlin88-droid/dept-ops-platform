package com.aidept.ops.config;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SystemAttachmentRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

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
    private FileStorageService fileStorageService;

    @BeforeEach
    void cleanDb() {
        List<SystemAttachment> existing = attachmentRepository.findAll();
        fileStorageService.deleteAttachments(existing);
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void testSeedPopulatesDemoDataAndIsIdempotent() {
        seedDataInitializer.seedIfEmpty();

        assertThat(categoryRepository.count()).isEqualTo(4);
        assertThat(systemRepository.count()).isEqualTo(4);

        List<ManagedSystem> systems = systemRepository.findAll();
        for (ManagedSystem sys : systems) {
            List<SystemAttachment> atts = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(sys.getId());
            assertThat(atts).anyMatch(a -> a.getBizType() == AttachmentBizType.ARCHITECTURE);
            assertThat(atts).anyMatch(a -> a.getBizType() == AttachmentBizType.PPT);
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
