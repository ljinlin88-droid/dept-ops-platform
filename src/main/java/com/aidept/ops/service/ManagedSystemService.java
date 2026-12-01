package com.aidept.ops.service;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.common.BusinessException;
import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.dto.AttachmentResponse;
import com.aidept.ops.dto.ManagedSystemDetailResponse;
import com.aidept.ops.dto.ManagedSystemRequest;
import com.aidept.ops.dto.ManagedSystemSummaryResponse;
import com.aidept.ops.dto.ServerDeploymentDto;
import com.aidept.ops.entity.ManagedSystem;
import com.aidept.ops.entity.ServerDeployment;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.entity.SystemCategory;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SystemAttachmentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ManagedSystemService {

    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ManagedSystemRepository systemRepository;
    private final SystemAttachmentRepository attachmentRepository;
    private final CategoryService categoryService;
    private final FileStorageService fileStorageService;
    private final EntityManager entityManager;

    public ManagedSystemService(ManagedSystemRepository systemRepository,
                                SystemAttachmentRepository attachmentRepository,
                                CategoryService categoryService,
                                FileStorageService fileStorageService,
                                EntityManager entityManager) {
        this.systemRepository = systemRepository;
        this.attachmentRepository = attachmentRepository;
        this.categoryService = categoryService;
        this.fileStorageService = fileStorageService;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<ManagedSystemSummaryResponse> listSystems(Long categoryId, SystemStatus status, String keyword) {
        String cleanKeyword = keyword == null ? null : keyword.trim();
        List<ManagedSystem> systems = systemRepository.searchSystems(categoryId, status, cleanKeyword);
        return systems.stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public ManagedSystemDetailResponse getSystemDetail(Long id) {
        ManagedSystem system = findOrThrow(id);
        return toDetail(system);
    }

    @Transactional
    public ManagedSystemDetailResponse createSystem(ManagedSystemRequest request) {
        SystemCategory category = categoryService.getEntity(request.categoryId());
        String systemCode = resolveSystemCode(request.systemCode(), null);

        if (systemRepository.existsBySystemCode(systemCode)) {
            throw new BusinessException(HttpStatus.CONFLICT, "系统编码已存在：" + systemCode);
        }

        ValidatedMedia media = validateAndLoadMedia(request, null);

        ManagedSystem system = new ManagedSystem();
        applyFields(system, category, systemCode, request, media.videoType(), media.videoUrl());
        replaceDeployments(system, request.deployments());
        system.setUpdatedAt(LocalDateTime.now());

        ManagedSystem saved = systemRepository.saveAndFlush(system);
        bindAttachments(saved, media.desiredAttachments());
        return toDetail(saved);
    }

    @Transactional
    public ManagedSystemDetailResponse updateSystem(Long id, ManagedSystemRequest request) {
        ManagedSystem system = findOrThrow(id);
        if (request.version() != null && !Objects.equals(system.getVersion(), request.version())) {
            throw new BusinessException(HttpStatus.CONFLICT, "内容已被他人修改，请刷新后再改");
        }
        SystemCategory category = categoryService.getEntity(request.categoryId());
        String systemCode = resolveSystemCode(request.systemCode(), system.getSystemCode());

        if (systemRepository.existsBySystemCodeAndIdNot(systemCode, id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "系统编码已存在：" + systemCode);
        }

        ValidatedMedia media = validateAndLoadMedia(request, id);

        entityManager.lock(system, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        applyFields(system, category, systemCode, request, media.videoType(), media.videoUrl());
        replaceDeployments(system, request.deployments());
        system.setUpdatedAt(LocalDateTime.now());

        ManagedSystem saved = systemRepository.saveAndFlush(system);
        syncAttachments(saved, media.desiredAttachments());
        return toDetail(saved);
    }

    @Transactional
    public void deleteSystem(Long id) {
        ManagedSystem system = findOrThrow(id);
        List<SystemAttachment> linked = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(id);
        List<String> paths = linked.stream().map(SystemAttachment::getStoredPath).toList();

        if (!linked.isEmpty()) {
            attachmentRepository.deleteAll(linked);
            attachmentRepository.flush();
        }
        systemRepository.delete(system);
        systemRepository.flush();
        fileStorageService.deletePhysicalFiles(paths);
    }

    private ManagedSystem findOrThrow(Long id) {
        return systemRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "被管系统不存在，编号=" + id));
    }

    private void applyFields(ManagedSystem system,
                             SystemCategory category,
                             String systemCode,
                             ManagedSystemRequest request,
                             PromoVideoType videoType,
                             String videoUrl) {
        system.setCategory(category);
        system.setSystemCode(systemCode);
        system.setName(request.name().trim());
        system.setStatus(request.status() != null ? request.status() : SystemStatus.RUNNING);
        system.setSummary(trimToNull(request.summary()));
        system.setDescription(request.description().trim());
        system.setPromoVideoType(videoType);
        system.setPromoVideoUrl(videoUrl);
        system.setDevOwner(request.devOwner().trim());
        system.setDevOwnerContact(trimToNull(request.devOwnerContact()));
        system.setOpsOwner(request.opsOwner().trim());
        system.setOpsOwnerContact(trimToNull(request.opsOwnerContact()));
        system.setAccessUrl(validateOptionalHttpUrl(request.accessUrl(), "系统访问地址"));
        system.setRepoUrl(validateOptionalHttpUrl(request.repoUrl(), "代码仓库地址"));
    }

    private void replaceDeployments(ManagedSystem system, List<ServerDeploymentDto> dtos) {
        system.clearDeployments();
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        for (int i = 0; i < dtos.size(); i++) {
            ServerDeploymentDto dto = dtos.get(i);
            ServerDeployment entity = new ServerDeployment();
            entity.setEnvName(dto.envName().trim());
            entity.setServerIp(dto.serverIp().trim());
            entity.setServerPort(trimToNull(dto.serverPort()));
            entity.setServerSpec(dto.serverSpec().trim());
            entity.setDeployPath(dto.deployPath().trim());
            entity.setStartCommand(dto.startCommand().trim());
            entity.setDeployNotes(trimToNull(dto.deployNotes()));
            entity.setSortOrder(dto.sortOrder() != null ? dto.sortOrder() : (i + 1) * 10);
            system.addDeployment(entity);
        }
    }

    private ValidatedMedia validateAndLoadMedia(ManagedSystemRequest request, Long ownerSystemId) {
        PromoVideoType videoType = request.promoVideoType() != null ? request.promoVideoType() : PromoVideoType.NONE;
        String videoUrl = null;
        List<SystemAttachment> desired = new ArrayList<>();

        if (videoType == PromoVideoType.LINK) {
            videoUrl = validateRequiredHttpUrl(request.promoVideoUrl(), "宣传视频链接");
        } else if (videoType == PromoVideoType.UPLOAD) {
            if (request.promoVideoFileId() == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "宣传视频选择本地上传时，必须先上传视频文件");
            }
            desired.add(loadAndVerifyAttachment(request.promoVideoFileId(), AttachmentBizType.PROMO_VIDEO, ownerSystemId));
        }

        for (Long pptId : uniqueNonNull(request.pptFileIds())) {
            desired.add(loadAndVerifyAttachment(pptId, AttachmentBizType.PPT, ownerSystemId));
        }
        for (Long archId : uniqueNonNull(request.architectureFileIds())) {
            desired.add(loadAndVerifyAttachment(archId, AttachmentBizType.ARCHITECTURE, ownerSystemId));
        }
        return new ValidatedMedia(videoType, videoUrl, desired);
    }

    private SystemAttachment loadAndVerifyAttachment(Long attachmentId,
                                                     AttachmentBizType expectedType,
                                                     Long ownerSystemId) {
        SystemAttachment attachment = fileStorageService.getAttachment(attachmentId);
        if (attachment.getBizType() != expectedType) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "附件类型不匹配（编号=" + attachmentId + "，期望 " + expectedType + "，实际 " + attachment.getBizType() + "）"
            );
        }
        if (attachment.getSystem() != null
                && !Objects.equals(attachment.getSystem().getId(), ownerSystemId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "附件（编号=" + attachmentId + "）已归属其他系统，禁止重复绑定");
        }
        return attachment;
    }

    private void bindAttachments(ManagedSystem system, List<SystemAttachment> desired) {
        for (SystemAttachment attachment : desired) {
            attachment.setSystem(system);
        }
        if (!desired.isEmpty()) {
            attachmentRepository.saveAll(desired);
        }
    }

    private void syncAttachments(ManagedSystem system, List<SystemAttachment> desired) {
        Set<Long> desiredIds = new LinkedHashSet<>();
        for (SystemAttachment attachment : desired) {
            desiredIds.add(attachment.getId());
            attachment.setSystem(system);
        }
        if (!desired.isEmpty()) {
            attachmentRepository.saveAll(desired);
        }

        List<SystemAttachment> existing = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(system.getId());
        List<SystemAttachment> removed = existing.stream()
                .filter(att -> !desiredIds.contains(att.getId()))
                .toList();
        if (!removed.isEmpty()) {
            fileStorageService.deleteAttachments(removed);
        }
    }

    private ManagedSystemSummaryResponse toSummary(ManagedSystem system) {
        List<ServerDeployment> deployments = system.getDeployments();
        String primaryIp = deployments.isEmpty() ? null : deployments.get(0).getServerIp();

        List<SystemAttachment> attachments = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(system.getId());
        boolean hasUploadedVideo = false;
        int pptCount = 0;
        int archCount = 0;
        for (SystemAttachment att : attachments) {
            if (att.getBizType() == AttachmentBizType.PROMO_VIDEO) {
                hasUploadedVideo = true;
            } else if (att.getBizType() == AttachmentBizType.PPT) {
                pptCount++;
            } else if (att.getBizType() == AttachmentBizType.ARCHITECTURE) {
                archCount++;
            }
        }
        boolean hasVideo = (system.getPromoVideoType() == PromoVideoType.LINK && system.getPromoVideoUrl() != null)
                || (system.getPromoVideoType() == PromoVideoType.UPLOAD && hasUploadedVideo);

        return new ManagedSystemSummaryResponse(
                system.getId(),
                system.getCategory().getId(),
                system.getCategory().getName(),
                system.getSystemCode(),
                system.getName(),
                system.getStatus(),
                system.getSummary(),
                system.getDevOwner(),
                system.getOpsOwner(),
                deployments.size(),
                primaryIp,
                system.getPromoVideoType(),
                hasVideo,
                pptCount,
                archCount,
                system.getUpdatedAt()
        );
    }

    private ManagedSystemDetailResponse toDetail(ManagedSystem system) {
        List<ServerDeploymentDto> deploymentDtos = system.getDeployments().stream()
                .map(ServerDeploymentDto::of)
                .toList();

        List<SystemAttachment> attachments = attachmentRepository.findBySystemIdOrderByCreatedAtAscIdAsc(system.getId());
        AttachmentResponse promoVideoFile = null;
        List<AttachmentResponse> pptFiles = new ArrayList<>();
        List<AttachmentResponse> architectureFiles = new ArrayList<>();

        for (SystemAttachment att : attachments) {
            AttachmentResponse dto = fileStorageService.toResponse(att);
            if (att.getBizType() == AttachmentBizType.PROMO_VIDEO && promoVideoFile == null) {
                promoVideoFile = dto;
            } else if (att.getBizType() == AttachmentBizType.PPT) {
                pptFiles.add(dto);
            } else if (att.getBizType() == AttachmentBizType.ARCHITECTURE) {
                architectureFiles.add(dto);
            }
        }

        return new ManagedSystemDetailResponse(
                system.getId(),
                system.getCategory().getId(),
                system.getCategory().getName(),
                system.getSystemCode(),
                system.getName(),
                system.getStatus(),
                system.getSummary(),
                system.getDescription(),
                system.getPromoVideoType(),
                system.getPromoVideoUrl(),
                promoVideoFile,
                pptFiles,
                architectureFiles,
                system.getDevOwner(),
                system.getDevOwnerContact(),
                system.getOpsOwner(),
                system.getOpsOwnerContact(),
                system.getAccessUrl(),
                system.getRepoUrl(),
                deploymentDtos,
                system.getCreatedAt(),
                system.getUpdatedAt(),
                system.getVersion()
        );
    }

    private String resolveSystemCode(String requested, String current) {
        if (requested != null && !requested.isBlank()) {
            return requested.trim().toUpperCase(Locale.ROOT);
        }
        if (current != null && !current.isBlank()) {
            return current;
        }
        String datePart = LocalDate.now().format(CODE_DATE_FMT);
        int rand = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "SYS-" + datePart + "-" + rand;
    }

    private String validateRequiredHttpUrl(String raw, String fieldLabel) {
        String value = trimToNull(raw);
        if (value == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, fieldLabel + "不能为空");
        }
        if (!isSafeHttpUrl(value)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, fieldLabel + "必须以 http:// 或 https:// 开头");
        }
        return value;
    }

    private String validateOptionalHttpUrl(String raw, String fieldLabel) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        if (!isSafeHttpUrl(value)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, fieldLabel + "必须以 http:// 或 https:// 开头");
        }
        return value;
    }

    private boolean isSafeHttpUrl(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            return scheme != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && host != null && !host.isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private List<Long> uniqueNonNull(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> set = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                set.add(id);
            }
        }
        return new ArrayList<>(set);
    }

    private String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ValidatedMedia(
            PromoVideoType videoType,
            String videoUrl,
            List<SystemAttachment> desiredAttachments
    ) {
    }
}
