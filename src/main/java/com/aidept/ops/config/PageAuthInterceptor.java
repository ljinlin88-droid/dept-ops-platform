package com.aidept.ops.config;

import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.SysUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
public class PageAuthInterceptor implements HandlerInterceptor {

    private final SysUserRepository userRepository;

    public PageAuthInterceptor(SysUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object rawId = session.getAttribute(AuthContext.SESSION_USER_ID);
            if (rawId instanceof Long userId) {
                SysUser user = userRepository.findById(userId).orElse(null);
                if (user != null && user.isEnabled()) {
                    return true;
                }
                session.invalidate();
            }
        }

        response.sendRedirect("/login.html");
        return false;
    }
}
