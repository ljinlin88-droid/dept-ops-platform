package com.aidept.ops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "请填写分类名称")
        @Size(max = 64, message = "分类名称不超过64字符")
        String name,
        @Size(max = 64, message = "分类编码不超过64字符")
        String code,
        @Size(max = 255, message = "分类备注不超过255字符")
        String description,
        Integer sortOrder
) {
}
