package com.aidept.ops.repository;

import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.entity.ManagedSystem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ManagedSystemRepository extends JpaRepository<ManagedSystem, Long> {

    long countByCategoryId(Long categoryId);

    boolean existsBySystemCode(String systemCode);

    boolean existsBySystemCodeAndIdNot(String systemCode, Long id);

    @Query("""
            SELECT DISTINCT s
            FROM ManagedSystem s
            LEFT JOIN s.deployments d
            WHERE (:categoryId IS NULL OR s.category.id = :categoryId)
              AND (:status IS NULL OR s.status = :status)
              AND (
                  :keyword IS NULL OR :keyword = '' OR
                  LOWER(s.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(s.systemCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(COALESCE(s.summary, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(s.description) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(s.devOwner) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(s.opsOwner) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                  LOWER(COALESCE(d.serverIp, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            ORDER BY s.updatedAt DESC, s.id DESC
            """)
    List<ManagedSystem> searchSystems(
            @Param("categoryId") Long categoryId,
            @Param("status") SystemStatus status,
            @Param("keyword") String keyword
    );
}
