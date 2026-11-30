package com.aidept.ops.dto;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.entity.SystemAttachment;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "附件文件元信息")
public record AttachmentResponse(
        @Schema(description = "附件ID") Long id,
        @Schema(description = "归属系统ID（未保存绑定前为空）") Long systemId,
        @Schema(description = "资料类型：PROMO_VIDEO(宣传视频) / PPT(汇报PPT) / ARCHITECTURE(架构图)") AttachmentBizType bizType,
        @Schema(description = "原始文件名") String originalName,
        @Schema(description = "文件 MIME 类型") String contentType,
        @Schema(description = "文件大小（字节）") Long fileSize,
        @Schema(description = "在线预览或流式播放地址") String previewUrl,
        @Schema(description = "原文件名下载地址") String downloadUrl,
        @Schema(description = "上传时间") LocalDateTime createdAt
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
