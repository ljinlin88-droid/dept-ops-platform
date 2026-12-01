package com.aidept.ops.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "修改当前登录账号密码请求")
public record ChangePasswordRequest(
        @Schema(description = "原密码", example = "Admin@2026")
        @NotBlank(message = "请输入原密码")
        String oldPassword,

        @Schema(description = "新密码（至少6位）", example = "NewAdmin@2026")
        @NotBlank(message = "请输入新密码")
        @Size(min = 6, max = 64, message = "新密码长度需在 6 到 64 位之间")
        String newPassword
) {
}
