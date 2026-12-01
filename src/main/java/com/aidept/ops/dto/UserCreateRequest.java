package com.aidept.ops.dto;

import com.aidept.ops.common.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "新增系统用户请求（仅 Boss）")
public record UserCreateRequest(
        @Schema(description = "登录账号（字母、数字、下划线或短横线）", example = "ops_zhang")
        @NotBlank(message = "登录账号不能为空")
        @Size(min = 2, max = 64, message = "登录账号长度需在 2 到 64 位之间")
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "登录账号仅支持字母、数字、下划线、点或短横线")
        String username,

        @Schema(description = "初始密码（至少6位）", example = "<请输入初始密码>")
        @NotBlank(message = "初始密码不能为空")
        @Size(min = 6, max = 64, message = "密码长度需在 6 到 64 位之间")
        String password,

        @Schema(description = "显示姓名", example = "张运维")
        @NotBlank(message = "显示姓名不能为空")
        @Size(max = 64, message = "显示姓名长度不能超过 64 字符")
        String displayName,

        @Schema(description = "角色：BOSS(老板) / ADMIN(管理员) / STAFF(普通员工)", example = "ADMIN")
        @NotNull(message = "角色不能为空")
        UserRole role,

        @Schema(description = "是否启用（默认 true）", example = "true")
        Boolean enabled
) {
}
