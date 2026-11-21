package com.aidept.ops.repository;

import com.aidept.ops.entity.ServerDeployment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServerDeploymentRepository extends JpaRepository<ServerDeployment, Long> {

    List<ServerDeployment> findBySystemIdOrderBySortOrderAscIdAsc(Long systemId);
}
