package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "被管系统完整运维档案详情")
public record ManagedSystemDetailResponse(
        @Schema(description = "系统ID") Long id,
        @Schema(description = "所属分类ID") Long categoryId,
        @Schema(description = "所属分类名称") String categoryName,
        @Schema(description = "系统编码") String systemCode,
        @Schema(description = "系统名称") String name,
        @Schema(description = "运行状态") SystemStatus status,
        @Schema(description = "一句话简介") String summary,
        @Schema(description = "功能描述") String description,
        @Schema(description = "宣传视频来源类型") PromoVideoType promoVideoType,
        @Schema(description = "宣传视频外链地址") String promoVideoUrl,
        @Schema(description = "本地上传的宣传视频附件") AttachmentResponse promoVideoFile,
        @Schema(description = "汇报PPT附件列表") List<AttachmentResponse> pptFiles,
        @Schema(description = "系统架构图附件列表") List<AttachmentResponse> architectureFiles,
        @Schema(description = "开发负责人") String devOwner,
        @Schema(description = "开发负责人联系方式") String devOwnerContact,
        @Schema(description = "运维负责人") String opsOwner,
        @Schema(description = "运维负责人联系方式") String opsOwnerContact,
        @Schema(description = "系统访问地址") String accessUrl,
        @Schema(description = "代码仓库地址") String repoUrl,
        @Schema(description = "服务器与部署信息列表") List<ServerDeploymentDto> deployments,
        @Schema(description = "创建时间") LocalDateTime createdAt,
        @Schema(description = "更新时间") LocalDateTime updatedAt,
        @Schema(description = "乐观锁版本号") Long version
) {
}
