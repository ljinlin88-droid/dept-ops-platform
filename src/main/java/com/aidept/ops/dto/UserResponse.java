package com.aidept.ops.dto;

import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.SysUser;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "用户信息与权限标识响应")
public record UserResponse(
        @Schema(description = "用户ID") Long id,
        @Schema(description = "登录账号") String username,
        @Schema(description = "显示姓名") String displayName,
        @Schema(description = "角色枚举：BOSS / ADMIN / STAFF") UserRole role,
        @Schema(description = "角色中文名称") String roleLabel,
        @Schema(description = "账号是否启用") boolean enabled,
        @Schema(description = "首次登录或密码被重置后是否必须先修改密码") boolean mustChangePassword,
        @Schema(description = "是否允许录入/编辑/删除系统与分类") boolean canWriteBusiness,
        @Schema(description = "是否允许管理账号与权限（仅 Boss）") boolean canManageUsers,
        @Schema(description = "创建时间") LocalDateTime createdAt,
        @Schema(description = "更新时间") LocalDateTime updatedAt
) {
    public static UserResponse of(SysUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.getRole().getLabel(),
                user.isEnabled(),
                user.isMustChangePassword(),
                user.getRole().canWriteBusiness(),
                user.getRole().canManageUsers(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
