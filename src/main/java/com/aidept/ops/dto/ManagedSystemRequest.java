package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "被管系统录入/更新请求参数")
public record ManagedSystemRequest(
        @Schema(description = "所属系统分类ID", example = "1")
        @NotNull(message = "所属系统分类不能为空")
        Long categoryId,

        @Schema(description = "系统编码（留空自动生成）", example = "AI-DEMO-05")
        @Size(max = 64, message = "系统编码长度不超过64字符")
        String systemCode,

        @Schema(description = "系统名称", example = "智能运维诊断助手")
        @NotBlank(message = "系统名称不能为空")
        @Size(max = 128, message = "系统名称长度不超过128字符")
        String name,

        @Schema(description = "运行状态：RUNNING(运行中) / MAINTENANCE(维护中) / DEPRECATED(待下线)", example = "RUNNING")
        SystemStatus status,

        @Schema(description = "一句话简介", example = "基于日志分析与知识图谱的内部故障辅助定位系统")
        @Size(max = 300, message = "系统简介长度不超过300字符")
        String summary,

        @Schema(description = "功能描述", example = "接入部门核心系统告警日志，提供自动聚类、根因排查与历史工单检索能力。")
        @NotBlank(message = "功能描述不能为空")
        @Size(max = 20000, message = "功能描述长度不超过20000字符")
        String description,

        @Schema(description = "宣传视频来源类型：NONE(暂不配置) / LINK(视频链接) / UPLOAD(本地上传)", example = "NONE")
        PromoVideoType promoVideoType,

        @Schema(description = "宣传视频外链地址（LINK 模式必填）")
        @Size(max = 512, message = "宣传视频链接长度不超过512字符")
        String promoVideoUrl,

        @Schema(description = "宣传视频附件ID（UPLOAD 模式必填）")
        Long promoVideoFileId,

        @Schema(description = "关联的汇报 PPT 附件ID列表")
        List<Long> pptFileIds,

        @Schema(description = "关联的系统架构图附件ID列表")
        List<Long> architectureFileIds,

        @Schema(description = "开发负责人", example = "周明")
        @NotBlank(message = "开发负责人不能为空")
        @Size(max = 64, message = "开发负责人长度不超过64字符")
        String devOwner,

        @Schema(description = "开发负责人联系方式", example = "zhouming@aidept.local")
        @Size(max = 128, message = "开发负责人联系方式长度不超过128字符")
        String devOwnerContact,

        @Schema(description = "运维负责人", example = "吴磊")
        @NotBlank(message = "运维负责人不能为空")
        @Size(max = 64, message = "运维负责人长度不超过64字符")
        String opsOwner,

        @Schema(description = "运维负责人联系方式", example = "wulei@aidept.local")
        @Size(max = 128, message = "运维负责人联系方式长度不超过128字符")
        String opsOwnerContact,

        @Schema(description = "系统访问地址（选填，需以 http:// 或 https:// 开头）")
        @Size(max = 512, message = "系统访问地址长度不超过512字符")
        String accessUrl,

        @Schema(description = "代码仓库地址（选填，需以 http:// 或 https:// 开头）")
        @Size(max = 512, message = "代码仓库地址长度不超过512字符")
        String repoUrl,

        @Schema(description = "服务器与部署信息列表")
        @Valid
        List<@NotNull(message = "服务器部署节点不能为空") @Valid ServerDeploymentDto> deployments,

        @Schema(description = "乐观锁版本号（更新系统时传入，版本不一致将返回409防止并发覆盖）")
        Long version
) {
}
