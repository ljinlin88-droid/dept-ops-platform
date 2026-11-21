package com.aidept.ops.dto;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.entity.SystemAttachment;

import java.time.LocalDateTime;

public record AttachmentResponse(
        Long id,
        Long systemId,
        AttachmentBizType bizType,
        String originalName,
        String contentType,
        Long fileSize,
        String previewUrl,
        String downloadUrl,
        LocalDateTime createdAt
) {
    public static AttachmentResponse of(SystemAttachment row) {
        Long sysId = row.getSystem() != null ? row.getSystem().getId() : null;
        return new AttachmentResponse(
                row.getId(),
                sysId,
                row.getBizType(),
                row.getOriginalName(),
                row.getContentType(),
                row.getFileSize(),
                "/api/v1/files/" + row.getId() + "/preview",
                "/api/v1/files/" + row.getId() + "/download",
                row.getCreatedAt()
        );
    }
}
