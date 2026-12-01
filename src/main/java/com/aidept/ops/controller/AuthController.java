package com.aidept.ops.controller;

import com.aidept.ops.common.ApiResponse;
import com.aidept.ops.config.AuthContext;
import com.aidept.ops.dto.ChangePasswordRequest;
import com.aidept.ops.dto.LoginRequest;
import com.aidept.ops.dto.UserResponse;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.service.UserAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "账号认证与会话", description = "账号密码登录、退出登录、查询当前登录身份与自助修改密码")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserAccountService accountService;

    public AuthController(UserAccountService accountService) {
        this.accountService = accountService;
    }

    @Operation(summary = "账号密码登录（成功后写入 HttpOnly 会话 Cookie）")
    @PostMapping("/login")
    public ApiResponse<UserResponse> login(@Valid @RequestBody LoginRequest req, HttpServletRequest httpReq) {
        SysUser account = accountService.authenticate(req);
        HttpSession existing = httpReq.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        HttpSession fresh = httpReq.getSession(true);
        fresh.setAttribute(AuthContext.SESSION_USER_ID, account.getId());
        return ApiResponse.ok(UserResponse.of(account));
    }

    @Operation(summary = "退出登录并销毁当前会话")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest httpReq) {
        HttpSession existing = httpReq.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        return ApiResponse.ok();
    }

    @Operation(summary = "查询当前登录用户信息与角色权限")
    @GetMapping("/me")
    public ApiResponse<UserResponse> currentProfile(HttpServletRequest httpReq) {
        return ApiResponse.ok(UserResponse.of(AuthContext.requireCurrentUser(httpReq)));
    }

    @Operation(summary = "修改当前登录账号的密码")
    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req,
                                            HttpServletRequest httpReq) {
        SysUser current = AuthContext.requireCurrentUser(httpReq);
        accountService.changeOwnPassword(current.getId(), req);
        return ApiResponse.ok();
    }
}
