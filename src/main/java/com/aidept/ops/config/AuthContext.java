package com.aidept.ops.config;

import com.aidept.ops.common.BusinessException;
import com.aidept.ops.entity.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public final class AuthContext {

    public static final String SESSION_USER_ID = "OPS_AUTH_USER_ID";
    public static final String SESSION_TOKEN_VERSION = "OPS_AUTH_TOKEN_VERSION";
    public static final String REQUEST_CURRENT_USER = "OPS_CURRENT_USER";

    private AuthContext() {
    }

    public static SysUser requireCurrentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(REQUEST_CURRENT_USER);
        if (attr instanceof SysUser user) {
            return user;
        }
        throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再访问");
    }
}
