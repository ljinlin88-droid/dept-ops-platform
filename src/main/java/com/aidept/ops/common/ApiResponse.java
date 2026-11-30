package com.aidept.ops.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "统一接口响应结构")
public record ApiResponse<T>(
        @Schema(description = "状态码（0 表示成功，非 0 为对应错误码）", example = "0")
        int code,
        @Schema(description = "提示信息", example = "ok")
        String message,
        @Schema(description = "业务返回数据")
        T data
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(0, "ok", null);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
