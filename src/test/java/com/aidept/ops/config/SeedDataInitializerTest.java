package com.aidept.ops.config;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SysBootstrapStateRepository;
import com.aidept.ops.repository.SysUserRepository;
import com.aidept.ops.repository.SystemAttachmentRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import com.aidept.ops.service.FileStorageService;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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
    private SysBootstrapStateRepository bootstrapStateRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private FileStorageService fileStorageService;

    @BeforeEach
    void cleanDb() {
        List<SystemAttachment> existing = attachmentRepository.findAll();
        fileStorageService.deleteAttachments(existing);
        systemRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        bootstrapStateRepository.deleteAll();
    }

    @Test
    void testSeedPopulatesDemoDataWithPoiPptxAndOneTimeBootstrapMarker() throws Exception {
        seedDataInitializer.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(categoryRepository.count()).isEqualTo(4);
        assertThat(systemRepository.count()).isEqualTo(4);

        // No hardcoded legacy default passwords; all initial accounts require password change
        for (SysUser user : userRepository.findAll()) {
            assertThat(user.isMustChangePassword()).isTrue();
            assertThat(passwordEncoder.matches("Boss@2026", user.getPasswordHash())).isFalse();
            assertThat(passwordEncoder.matches("Admin@2026", user.getPasswordHash())).isFalse();
            assertThat(passwordEncoder.matches("Staff@2026", user.getPasswordHash())).isFalse();
        }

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

            // Verify both PPTX files are complete Apache POI OOXML archives with master, layout, theme & 2 slides
            for (SystemAttachment ppt : ppts) {
                byte[] pptBytes = Files.readAllBytes(fileStorageService.resolveFilePath(ppt));
                Set<String> entryNames = new HashSet<>();
                try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(pptBytes))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null) {
                        entryNames.add(entry.getName());
                    }
                }
                assertThat(entryNames).anyMatch(n -> n.startsWith("ppt/slideMasters/slideMaster"));
                assertThat(entryNames).anyMatch(n -> n.startsWith("ppt/slideLayouts/slideLayout"));
                assertThat(entryNames).anyMatch(n -> n.startsWith("ppt/theme/theme"));

                try (XMLSlideShow parsed = new XMLSlideShow(new ByteArrayInputStream(pptBytes))) {
                    assertThat(parsed.getSlides()).hasSize(2);
                    assertThat(parsed.getSlideMasters()).isNotEmpty();
                }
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

        // Even after deleting ALL categories and systems, restarting/seeding must NOT re-populate demo data
        fileStorageService.deleteAttachments(attachmentRepository.findAll());
        systemRepository.deleteAll();
        categoryRepository.deleteAll();

        seedDataInitializer.seedIfEmpty();
        assertThat(categoryRepository.count()).isZero();
        assertThat(systemRepository.count()).isZero();
    }

    @Test
    void testProductionBootstrapWithoutDemoSeedCreatesOnlyRandomBossAndRejectsLegacyPasswords() {
        seedDataInitializer.initialize(false, null, null, null);

        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(categoryRepository.count()).isZero();
        assertThat(userRepository.existsByUsernameIgnoreCase("admin")).isFalse();
        assertThat(userRepository.existsByUsernameIgnoreCase("staff")).isFalse();

        SysUser boss = userRepository.findByUsernameIgnoreCase("boss").orElseThrow();
        assertThat(boss.getRole()).isEqualTo(UserRole.BOSS);
        assertThat(boss.isEnabled()).isTrue();
        assertThat(boss.isMustChangePassword()).isTrue();
        assertThat(passwordEncoder.matches("Boss@2026", boss.getPasswordHash())).isFalse();
    }

    @Test
    void testProductionBootstrapUsesConfiguredEnvPasswordAndForcesFirstChange() {
        seedDataInitializer.initialize(false, "InitSecret#9876", null, null);

        assertThat(userRepository.count()).isEqualTo(1);
        SysUser boss = userRepository.findByUsernameIgnoreCase("boss").orElseThrow();
        assertThat(passwordEncoder.matches("InitSecret#9876", boss.getPasswordHash())).isTrue();
        assertThat(boss.isMustChangePassword()).isTrue();
    }
}
