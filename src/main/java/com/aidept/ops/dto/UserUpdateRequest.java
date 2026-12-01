package com.aidept.ops.dto;

import com.aidept.ops.common.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "编辑用户信息/角色/重置密码请求（仅 Boss）")
public record UserUpdateRequest(
        @Schema(description = "显示姓名", example = "张运维")
        @NotBlank(message = "显示姓名不能为空")
        @Size(max = 64, message = "显示姓名长度不能超过 64 字符")
        String displayName,

        @Schema(description = "角色：BOSS / ADMIN / STAFF", example = "ADMIN")
        @NotNull(message = "角色不能为空")
        UserRole role,

        @Schema(description = "是否启用", example = "true")
        @NotNull(message = "启用状态不能为空")
        Boolean enabled,

        @Schema(description = "重置新密码（留空表示不修改密码）")
        @Size(max = 64, message = "密码长度不能超过 64 位")
        String password
) {
}
