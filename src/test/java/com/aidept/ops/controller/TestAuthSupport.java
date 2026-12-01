package com.aidept.ops.controller;

import com.aidept.ops.common.UserRole;
import com.aidept.ops.config.AuthContext;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.SysUserRepository;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;

final class TestAuthSupport {

    private TestAuthSupport() {
    }

    static MockHttpSession bossSession(SysUserRepository userRepository, PasswordEncoder encoder) {
        SysUser boss = userRepository.findByUsernameIgnoreCase("test_boss").orElseGet(() -> {
            SysUser u = new SysUser();
            u.setUsername("test_boss");
            u.setPasswordHash(encoder.encode("TestBoss@2026"));
            u.setDisplayName("测试Boss");
            u.setRole(UserRole.BOSS);
            u.setEnabled(true);
            u.setMustChangePassword(false);
            u.setTokenVersion(0L);
            return userRepository.save(u);
        });
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthContext.SESSION_USER_ID, boss.getId());
        session.setAttribute(AuthContext.SESSION_TOKEN_VERSION, boss.getTokenVersion());
        return session;
    }
}
