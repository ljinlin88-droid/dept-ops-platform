package com.aidept.ops.repository;

import com.aidept.ops.entity.SystemCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SystemCategoryRepository extends JpaRepository<SystemCategory, Long> {

    List<SystemCategory> findAllByOrderBySortOrderAscIdAsc();

    boolean existsByName(String name);

    boolean existsByCode(String code);

    boolean existsByNameAndIdNot(String name, Long id);

    boolean existsByCodeAndIdNot(String code, Long id);
}
