package com.aidept.ops.controller;

import com.aidept.ops.common.ApiResponse;
import com.aidept.ops.config.AuthContext;
import com.aidept.ops.config.security.BossOnly;
import com.aidept.ops.dto.UserCreateRequest;
import com.aidept.ops.dto.UserResponse;
import com.aidept.ops.dto.UserUpdateRequest;
import com.aidept.ops.service.UserAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@BossOnly
@Tag(name = "账号与角色权限管理（仅Boss）", description = "供 Boss 账号维护管理员和员工账号、角色分配、启停与重置密码")
@RestController
@RequestMapping("/api/v1/users")
public class AccountAdminController {

    private final UserAccountService accountService;

    public AccountAdminController(UserAccountService accountService) {
        this.accountService = accountService;
    }

    @Operation(summary = "查看所有用户账号及角色权限")
    @GetMapping
    public ApiResponse<List<UserResponse>> listAccounts() {
        return ApiResponse.ok(accountService.listAll());
    }

    @Operation(summary = "新增管理员或员工账号")
    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createAccount(@Valid @RequestBody UserCreateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(accountService.createAccount(req)));
    }

    @Operation(summary = "调整账号角色、姓名、启停状态或重置密码")
    @PutMapping("/{id}")
    public ApiResponse<UserResponse> updateAccount(
            @Parameter(description = "用户ID", example = "2") @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest req,
            HttpServletRequest httpReq) {
        return ApiResponse.ok(accountService.updateAccount(id, req, AuthContext.requireCurrentUser(httpReq)));
    }

    @Operation(summary = "删除指定用户账号（禁止删除自己或最后一个 Boss）")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteAccount(
            @Parameter(description = "用户ID", example = "3") @PathVariable Long id,
            HttpServletRequest httpReq) {
        accountService.deleteAccount(id, AuthContext.requireCurrentUser(httpReq));
        return ApiResponse.ok();
    }
}
