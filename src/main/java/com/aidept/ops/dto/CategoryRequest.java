package com.aidept.ops.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "系统分类新增/修改请求参数")
public record CategoryRequest(
        @Schema(description = "分类名称", example = "大模型与智能体")
        @NotBlank(message = "请填写分类名称")
        @Size(max = 64, message = "分类名称不超过64字符")
        String name,

        @Schema(description = "分类编码（留空自动生成）", example = "LLM_AGENT")
        @Size(max = 64, message = "分类编码不超过64字符")
        String code,

        @Schema(description = "分类说明", example = "部门大模型与智能体应用平台")
        @Size(max = 255, message = "分类备注不超过255字符")
        String description,

        @Schema(description = "排序权重（越小越靠前）", example = "10")
        Integer sortOrder
) {
}
