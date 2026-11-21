package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;

import java.time.LocalDateTime;
import java.util.List;

public record ManagedSystemDetailResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String systemCode,
        String name,
        SystemStatus status,
        String summary,
        String description,
        PromoVideoType promoVideoType,
        String promoVideoUrl,
        AttachmentResponse promoVideoFile,
        List<AttachmentResponse> pptFiles,
        List<AttachmentResponse> architectureFiles,
        String devOwner,
        String devOwnerContact,
        String opsOwner,
        String opsOwnerContact,
        String accessUrl,
        String repoUrl,
        List<ServerDeploymentDto> deployments,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
