package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ManagedSystemRequest(
        @NotNull(message = "所属系统分类不能为空")
        Long categoryId,

        @Size(max = 64, message = "系统编码长度不超过64字符")
        String systemCode,

        @NotBlank(message = "系统名称不能为空")
        @Size(max = 128, message = "系统名称长度不超过128字符")
        String name,

        SystemStatus status,

        @Size(max = 300, message = "系统简介长度不超过300字符")
        String summary,

        @NotBlank(message = "功能描述不能为空")
        String description,

        PromoVideoType promoVideoType,

        @Size(max = 512, message = "宣传视频链接长度不超过512字符")
        String promoVideoUrl,

        Long promoVideoFileId,
        List<Long> pptFileIds,
        List<Long> architectureFileIds,

        @NotBlank(message = "开发负责人不能为空")
        @Size(max = 64, message = "开发负责人长度不超过64字符")
        String devOwner,

        @Size(max = 128, message = "开发负责人联系方式长度不超过128字符")
        String devOwnerContact,

        @NotBlank(message = "运维负责人不能为空")
        @Size(max = 64, message = "运维负责人长度不超过64字符")
        String opsOwner,

        @Size(max = 128, message = "运维负责人联系方式长度不超过128字符")
        String opsOwnerContact,

        @Size(max = 512, message = "系统访问地址长度不超过512字符")
        String accessUrl,

        @Size(max = 512, message = "代码仓库地址长度不超过512字符")
        String repoUrl,

        @Valid
        List<@NotNull(message = "服务器部署节点不能为空") @Valid ServerDeploymentDto> deployments
) {
}
