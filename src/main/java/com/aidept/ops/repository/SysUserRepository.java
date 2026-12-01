package com.aidept.ops.repository;

import com.aidept.ops.common.UserRole;
import com.aidept.ops.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SysUserRepository extends JpaRepository<SysUser, Long> {

    Optional<SysUser> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

    long countByRoleAndEnabledTrue(UserRole role);

    List<SysUser> findAllByOrderByIdAsc();
}
