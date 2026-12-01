package com.aidept.ops.config;

import com.aidept.ops.common.BusinessException;
import com.aidept.ops.config.security.BossOnly;
import com.aidept.ops.config.security.PublicApi;
import com.aidept.ops.config.security.SelfService;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.SysUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.servlet.error.BasicErrorController;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.RequestPath;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.util.Objects;

/**
 * 统一认证与权限拦截器：
 * <ul>
 *     <li>对所有控制器接口，直接基于 Spring 路由解析后的 {@link HandlerMethod} 与安全注解判断权限，
 *         不依赖原始 URL 字符串比对，从根本上杜绝 URL 编码（如 {@code %75sers}）和路径参数（如 {@code ;x=1}）绕过。</li>
 *     <li>校验数据库最新用户状态与 {@code tokenVersion}，账号停用、改密、重置密码或角色变更后旧会话立即失效。</li>
 *     <li>账号处于首次登录强制改密状态时，仅放行查询本人信息、改密与登出接口。</li>
 *     <li>接口文档（{@code /api-docs.html}、{@code /swagger-ui/**}、{@code /v3/api-docs/**}）默认要求登录，并可通过配置关闭。</li>
 * </ul>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final SysUserRepository userRepository;
    private final boolean docsEnabled;

    public AuthInterceptor(SysUserRepository userRepository,
                           @Value("${app.docs.enabled:true}") boolean docsEnabled) {
        this.userRepository = userRepository;
        this.docsEnabled = docsEnabled;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        if (handler instanceof HandlerMethod hm) {
            return handleControllerMethod(request, response, hm);
        }

        return handleStaticOrViewRequest(request, response);
    }

    private boolean handleControllerMethod(HttpServletRequest request,
                                           HttpServletResponse response,
                                           HandlerMethod hm) throws IOException {
        Class<?> controllerClass = hm.getBeanType();

        // Allow Spring Boot's internal error controller to render error responses
        if (BasicErrorController.class.isAssignableFrom(controllerClass)) {
            return true;
        }

        // OpenAPI / Swagger UI endpoints provided by springdoc
        if (controllerClass.getPackageName().startsWith("org.springdoc")) {
            if (!docsEnabled) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "接口文档已关闭");
            }
            SysUser user = resolveValidSessionUser(request);
            boolean wantsHtml = isSwaggerHtmlRequest(request);
            if (user == null) {
                if (wantsHtml) {
                    applyNoStore(response);
                    response.sendRedirect("/login.html");
                    return false;
                }
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再访问");
            }
            if (user.isMustChangePassword()) {
                if (wantsHtml) {
                    applyNoStore(response);
                    response.sendRedirect("/");
                    return false;
                }
                throw new BusinessException(HttpStatus.FORBIDDEN, "首次登录或密码被重置后，请先修改密码再访问其他功能");
            }
            request.setAttribute(AuthContext.REQUEST_CURRENT_USER, user);
            return true;
        }

        // Explicitly public endpoints (login / logout)
        if (hasAnnotation(hm, PublicApi.class)) {
            return true;
        }

        SysUser currentUser = resolveValidSessionUser(request);
        if (currentUser == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再访问");
        }
        request.setAttribute(AuthContext.REQUEST_CURRENT_USER, currentUser);

        // Self-service endpoints (/api/v1/auth/me, /api/v1/auth/change-password)
        if (hasAnnotation(hm, SelfService.class)) {
            return true;
        }

        // Enforce password change before accessing any other feature
        if (currentUser.isMustChangePassword()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "首次登录或密码被重置后，请先修改密码再访问其他功能");
        }

        // Boss-only endpoints (user & role management)
        if (hasAnnotation(hm, BossOnly.class)) {
            if (!currentUser.getRole().canManageUsers()) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "权限不足：仅 Boss 账号可管理用户与角色权限");
            }
            return true;
        }

        // All non-read operations on business controllers require BOSS or ADMIN
        String method = request.getMethod();
        boolean isReadMethod = HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
        if (!isReadMethod && !currentUser.getRole().canWriteBusiness()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "权限不足：当前为普通员工只读账号，仅支持查看与下载");
        }

        return true;
    }

    private boolean handleStaticOrViewRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String normalizedPath = getNormalizedApplicationPath(request);

        // Protected main HTML entry pages: always redirect to login page when unauthenticated
        if ("/".equals(normalizedPath) || "/index.html".equals(normalizedPath)) {
            applyNoStore(response);
            SysUser user = resolveValidSessionUser(request);
            if (user == null) {
                response.sendRedirect("/login.html");
                return false;
            }
            request.setAttribute(AuthContext.REQUEST_CURRENT_USER, user);
            return true;
        }

        // Protected interactive API docs & Swagger static assets
        if ("/api-docs.html".equals(normalizedPath)
                || "/swagger-ui.html".equals(normalizedPath)
                || normalizedPath.startsWith("/swagger-ui/")) {
            if (!docsEnabled) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "接口文档已关闭");
            }
            applyNoStore(response);
            SysUser user = resolveValidSessionUser(request);
            if (user == null) {
                response.sendRedirect("/login.html");
                return false;
            }
            if (user.isMustChangePassword()) {
                response.sendRedirect("/");
                return false;
            }
            request.setAttribute(AuthContext.REQUEST_CURRENT_USER, user);
            return true;
        }

        // Public login page & static assets (/login.html, /css/**, /js/**, /favicon.ico)
        // Other unmatched paths (such as /api/v1/users/) fall through to Spring's NoResourceFoundException -> 404.
        return true;
    }

    private SysUser resolveValidSessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object rawId = session.getAttribute(AuthContext.SESSION_USER_ID);
        Object rawTokenVersion = session.getAttribute(AuthContext.SESSION_TOKEN_VERSION);
        if (!(rawId instanceof Long userId) || !(rawTokenVersion instanceof Long sessionTokenVersion)) {
            session.invalidate();
            return null;
        }

        SysUser currentUser = userRepository.findById(userId).orElse(null);
        if (currentUser == null
                || !currentUser.isEnabled()
                || !Objects.equals(sessionTokenVersion, currentUser.getTokenVersion())) {
            session.invalidate();
            return null;
        }
        return currentUser;
    }

    private boolean hasAnnotation(HandlerMethod hm, Class<? extends Annotation> annotationType) {
        return AnnotatedElementUtils.hasAnnotation(hm.getMethod(), annotationType)
                || AnnotatedElementUtils.hasAnnotation(hm.getBeanType(), annotationType);
    }

    private String getNormalizedApplicationPath(HttpServletRequest request) {
        RequestPath parsed = ServletRequestPathUtils.hasParsedRequestPath(request)
                ? ServletRequestPathUtils.getParsedRequestPath(request)
                : ServletRequestPathUtils.parseAndCache(request);
        StringBuilder sb = new StringBuilder();
        for (PathContainer.Element el : parsed.pathWithinApplication().elements()) {
            if (el instanceof PathContainer.PathSegment seg) {
                sb.append('/').append(seg.valueToMatch());
            }
        }
        return sb.isEmpty() ? "/" : sb.toString();
    }

    private boolean isSwaggerHtmlRequest(HttpServletRequest request) {
        String path = getNormalizedApplicationPath(request);
        if (path.startsWith("/v3/api-docs")) {
            return false;
        }
        if ("/swagger-ui.html".equals(path) || path.startsWith("/swagger-ui/")) {
            return true;
        }
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return accept != null && accept.contains("text/html");
    }

    private void applyNoStore(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
    }
}
