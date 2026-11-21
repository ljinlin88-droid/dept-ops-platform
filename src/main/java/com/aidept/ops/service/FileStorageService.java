package com.aidept.ops.service;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.BusinessException;
import com.aidept.ops.config.StorageProperties;
import com.aidept.ops.dto.AttachmentResponse;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.repository.SystemAttachmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    private static final Map<AttachmentBizType, Set<String>> ALLOWED_EXTENSIONS = Map.of(
            AttachmentBizType.PROMO_VIDEO, Set.of("mp4", "webm", "mov", "m4v"),
            AttachmentBizType.PPT, Set.of("ppt", "pptx", "pdf"),
            AttachmentBizType.ARCHITECTURE, Set.of("png", "jpg", "jpeg", "webp", "svg", "pdf")
    );

    private static final Map<String, String> MIME_BY_EXT = Map.ofEntries(
            Map.entry("mp4", "video/mp4"),
            Map.entry("webm", "video/webm"),
            Map.entry("mov", "video/quicktime"),
            Map.entry("m4v", "video/x-m4v"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("pdf", "application/pdf"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("webp", "image/webp"),
            Map.entry("svg", "image/svg+xml")
    );

    private final StorageProperties storageProperties;
    private final SystemAttachmentRepository attachmentRepository;

    public FileStorageService(StorageProperties storageProperties,
                              SystemAttachmentRepository attachmentRepository) {
        this.storageProperties = storageProperties;
        this.attachmentRepository = attachmentRepository;
    }

    @Transactional
    public AttachmentResponse upload(MultipartFile file, AttachmentBizType bizType) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "上传文件不能为空");
        }
        if (file.getSize() > storageProperties.getMaxFileSizeBytes()) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "文件大小超过允许上限");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename());
        String ext = extractAndValidateExtension(safeName, bizType);
        String relativePath = buildRelativePath(bizType, ext);
        Path target = resolveUnderRoot(relativePath);

        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            registerRollbackCleanup(relativePath);
        } catch (IOException ex) {
            log.error("Failed to save uploaded file to {}", target, ex);
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "文件写入本地存储失败");
        }

        String contentType = MIME_BY_EXT.getOrDefault(ext,
                file.getContentType() != null ? file.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE);

        SystemAttachment record = new SystemAttachment();
        record.setBizType(bizType);
        record.setOriginalName(safeName);
        record.setStoredPath(relativePath);
        record.setContentType(contentType);
        record.setFileSize(file.getSize());

        return AttachmentResponse.of(attachmentRepository.save(record));
    }

    @Transactional
    public SystemAttachment storeBytes(byte[] content,
                                       String originalName,
                                       String contentType,
                                       AttachmentBizType bizType,
                                       ManagedSystem system) {
        String safeName = sanitizeFilename(originalName);
        String ext = extractAndValidateExtension(safeName, bizType);
        String relativePath = buildRelativePath(bizType, ext);
        Path target = resolveUnderRoot(relativePath);

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            registerRollbackCleanup(relativePath);
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "写入示例附件失败: " + safeName);
        }

        SystemAttachment record = new SystemAttachment();
        record.setSystem(system);
        record.setBizType(bizType);
        record.setOriginalName(safeName);
        record.setStoredPath(relativePath);
        record.setContentType(contentType != null ? contentType : MIME_BY_EXT.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM_VALUE));
        record.setFileSize((long) content.length);
        return attachmentRepository.save(record);
    }

    @Transactional(readOnly = true)
    public SystemAttachment getAttachment(Long id) {
        return attachmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "附件不存在，编号=" + id));
    }

    public Path resolveFilePath(SystemAttachment attachment) {
        Path path = resolveUnderRoot(attachment.getStoredPath());
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "附件文件在存储目录中不存在：" + attachment.getOriginalName());
        }
        return path;
    }

    @Transactional
    public void deleteAttachment(Long id) {
        SystemAttachment attachment = getAttachment(id);
        if (attachment.getSystem() != null) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "该附件已关联到系统档案，请通过编辑或删除对应系统来移除"
            );
        }
        deleteAttachments(List.of(attachment));
    }

    @Transactional
    public void deleteAttachments(Collection<SystemAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return;
        }
        List<String> pathsToRemove = attachments.stream()
                .map(SystemAttachment::getStoredPath)
                .toList();
        attachmentRepository.deleteAll(attachments);
        attachmentRepository.flush();
        deletePhysicalFiles(pathsToRemove);
    }

    public void deletePhysicalFiles(Collection<String> relativePaths) {
        if (relativePaths == null || relativePaths.isEmpty()) {
            return;
        }
        List<String> snapshot = List.copyOf(relativePaths);
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String relPath : snapshot) {
                        deletePhysicalFile(relPath);
                    }
                }
            });
        } else {
            for (String relPath : snapshot) {
                deletePhysicalFile(relPath);
            }
        }
    }

    @Scheduled(fixedDelayString = "${app.storage.orphan-cleanup-interval-ms:3600000}")
    @Transactional
    public void scheduledOrphanCleanup() {
        int cleaned = cleanupOrphanFiles(Duration.ofHours(24));
        if (cleaned > 0) {
            log.info("Cleaned up {} expired orphan attachment files", cleaned);
        }
    }

    @Transactional
    public int cleanupOrphanFiles(Duration maxAge) {
        LocalDateTime threshold = LocalDateTime.now().minus(maxAge);
        List<SystemAttachment> orphans = attachmentRepository.findBySystemIdIsNullAndCreatedAtBefore(threshold);
        deleteAttachments(orphans);
        return orphans.size();
    }

    private void registerRollbackCleanup(String relativePath) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deletePhysicalFile(relativePath);
                    }
                }
            });
        }
    }

    public AttachmentResponse toResponse(SystemAttachment attachment) {
        return AttachmentResponse.of(attachment);
    }

    private void deletePhysicalFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Path target = resolveUnderRoot(relativePath);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Failed to remove local attachment file: {}", relativePath, ex);
        }
    }

    private Path uploadRoot() {
        return Path.of(storageProperties.getUploadDir()).toAbsolutePath().normalize();
    }

    private Path resolveUnderRoot(String relativePath) {
        Path root = uploadRoot();
        Path resolved = root.resolve(relativePath).normalize();
        if (!resolved.startsWith(root)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "非法的文件存储路径");
        }
        return resolved;
    }

    private String buildRelativePath(AttachmentBizType bizType, String ext) {
        String folder = bizType.name().toLowerCase(Locale.ROOT);
        String ym = LocalDate.now().format(MONTH_FMT);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        return folder + "/" + ym + "/" + filename;
    }

    private String sanitizeFilename(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件名不能为空");
        }
        String normalized = rawName.replace("\\", "/");
        int lastSlash = normalized.lastIndexOf('/');
        String base = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
        base = base.replaceAll("[\\r\\n\\t\\x00-\\x1F]", "").trim();
        if (base.isEmpty() || base.equals(".") || base.equals("..")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件名不合法");
        }
        if (base.length() > 240) {
            base = base.substring(base.length() - 240);
        }
        return base;
    }

    private String extractAndValidateExtension(String filename, AttachmentBizType bizType) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件缺少合法扩展名");
        }
        String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        Set<String> allowed = ALLOWED_EXTENSIONS.getOrDefault(bizType, Set.of());
        if (!allowed.contains(ext)) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "不支持的文件类型 ." + ext + "，允许类型：" + String.join(", ", allowed)
            );
        }
        return ext;
    }
}
