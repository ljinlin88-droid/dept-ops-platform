package com.aidept.ops.config;

import com.aidept.ops.common.BusinessException;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.SysUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final SysUserRepository userRepository;

    public AuthInterceptor(SysUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再访问");
        }
        Object rawId = session.getAttribute(AuthContext.SESSION_USER_ID);
        if (!(rawId instanceof Long userId)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再访问");
        }

        SysUser currentUser = userRepository.findById(userId).orElse(null);
        if (currentUser == null || !currentUser.isEnabled()) {
            session.invalidate();
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "登录会话已失效或账号已被禁用，请重新登录");
        }

        request.setAttribute(AuthContext.REQUEST_CURRENT_USER, currentUser);

        String path = request.getRequestURI();
        String method = request.getMethod();

        // Boss-only user management endpoints
        if (path.equals("/api/v1/users") || path.startsWith("/api/v1/users/")) {
            if (!currentUser.getRole().canManageUsers()) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "权限不足：仅 Boss 账号可管理用户与角色权限");
            }
            return true;
        }

        // Write operations on business resources require BOSS or ADMIN
        boolean isReadMethod = HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
        boolean isBusinessPath = path.startsWith("/api/v1/systems")
                || path.startsWith("/api/v1/categories")
                || path.startsWith("/api/v1/files");
        if (isBusinessPath && !isReadMethod && !currentUser.getRole().canWriteBusiness()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "权限不足：当前为普通员工只读账号，仅支持查看与下载");
        }

        return true;
    }
}
