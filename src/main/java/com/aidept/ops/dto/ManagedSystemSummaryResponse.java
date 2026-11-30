package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "被管系统台账列表摘要")
public record ManagedSystemSummaryResponse(
        @Schema(description = "系统ID") Long id,
        @Schema(description = "所属分类ID") Long categoryId,
        @Schema(description = "所属分类名称") String categoryName,
        @Schema(description = "系统编码") String systemCode,
        @Schema(description = "系统名称") String name,
        @Schema(description = "运行状态") SystemStatus status,
        @Schema(description = "一句话简介") String summary,
        @Schema(description = "开发负责人") String devOwner,
        @Schema(description = "运维负责人") String opsOwner,
        @Schema(description = "服务器部署节点数量") int serverCount,
        @Schema(description = "主服务器IP") String primaryIp,
        @Schema(description = "宣传视频来源类型") PromoVideoType promoVideoType,
        @Schema(description = "是否已配置宣传视频") boolean hasVideo,
        @Schema(description = "已上传汇报PPT数量") int pptCount,
        @Schema(description = "已上传架构图数量") int architectureCount,
        @Schema(description = "最近更新时间") LocalDateTime updatedAt
) {
}
