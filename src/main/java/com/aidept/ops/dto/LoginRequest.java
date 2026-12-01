package com.aidept.ops.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "账号登录请求")
public record LoginRequest(
        @Schema(description = "登录账号", example = "<请输入账号>")
        @NotBlank(message = "请输入登录账号")
        String username,

        @Schema(description = "登录密码", example = "<请输入密码>")
        @NotBlank(message = "请输入登录密码")
        String password
) {
}
