package com.aidept.ops.service;

import com.aidept.ops.common.BusinessException;
import com.aidept.ops.common.UserRole;
import com.aidept.ops.dto.ChangePasswordRequest;
import com.aidept.ops.dto.LoginRequest;
import com.aidept.ops.dto.UserCreateRequest;
import com.aidept.ops.dto.UserResponse;
import com.aidept.ops.dto.UserUpdateRequest;
import com.aidept.ops.entity.SysUser;
import com.aidept.ops.repository.SysUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class UserAccountService {

    private final SysUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(SysUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public SysUser authenticate(LoginRequest req) {
        String uname = req.username().trim();
        SysUser user = users.findByUsernameIgnoreCase(uname)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "账号或密码错误"));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        if (!user.isEnabled()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "该账号已被停用，请联系 Boss 恢复");
        }
        return user;
    }

    @Transactional
    public void changeOwnPassword(Long userId, ChangePasswordRequest req) {
        SysUser user = findOrThrow(userId);
        if (!passwordEncoder.matches(req.oldPassword(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "原密码输入不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        users.save(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        return users.findAllByOrderByIdAsc().stream()
                .map(UserResponse::of)
                .toList();
    }

    @Transactional
    public UserResponse createAccount(UserCreateRequest req) {
        String uname = req.username().trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(uname)) {
            throw new BusinessException(HttpStatus.CONFLICT, "登录账号已存在：" + uname);
        }
        SysUser row = new SysUser();
        row.setUsername(uname);
        row.setPasswordHash(passwordEncoder.encode(req.password()));
        row.setDisplayName(req.displayName().trim());
        row.setRole(req.role());
        row.setEnabled(req.enabled() == null ? Boolean.TRUE : req.enabled());
        return UserResponse.of(users.save(row));
    }

    @Transactional
    public UserResponse updateAccount(Long id, UserUpdateRequest req, SysUser operator) {
        SysUser target = findOrThrow(id);
        boolean isSelf = Objects.equals(target.getId(), operator.getId());
        if (isSelf && !Boolean.TRUE.equals(req.enabled())) {
            throw new BusinessException(HttpStatus.CONFLICT, "不能停用当前正在使用的登录账号");
        }
        boolean wasActiveBoss = target.getRole() == UserRole.BOSS && target.isEnabled();
        boolean willRemainActiveBoss = req.role() == UserRole.BOSS && Boolean.TRUE.equals(req.enabled());
        if (wasActiveBoss && !willRemainActiveBoss && users.countByRoleAndEnabledTrue(UserRole.BOSS) <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "系统必须至少保留一个启用状态的 Boss 账号");
        }

        target.setDisplayName(req.displayName().trim());
        target.setRole(req.role());
        target.setEnabled(req.enabled());

        if (req.password() != null && !req.password().isBlank()) {
            if (req.password().length() < 6) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "重置密码长度不能少于 6 位");
            }
            target.setPasswordHash(passwordEncoder.encode(req.password()));
        }
        return UserResponse.of(users.save(target));
    }

    @Transactional
    public void deleteAccount(Long id, SysUser operator) {
        SysUser target = findOrThrow(id);
        if (Objects.equals(target.getId(), operator.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "不能删除当前正在使用的登录账号");
        }
        if (target.getRole() == UserRole.BOSS && target.isEnabled()
                && users.countByRoleAndEnabledTrue(UserRole.BOSS) <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "不能删除最后一个启用状态的 Boss 账号");
        }
        users.delete(target);
    }

    private SysUser findOrThrow(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "用户账号不存在，编号=" + id));
    }
}
