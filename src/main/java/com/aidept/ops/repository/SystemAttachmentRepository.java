package com.aidept.ops.repository;

import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.entity.SystemAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SystemAttachmentRepository extends JpaRepository<SystemAttachment, Long> {

    List<SystemAttachment> findBySystemIdOrderByCreatedAtAscIdAsc(Long systemId);

    List<SystemAttachment> findBySystemIdAndBizTypeOrderByCreatedAtAscIdAsc(Long systemId, AttachmentBizType bizType);

    List<SystemAttachment> findBySystemIdIsNullAndCreatedAtBefore(LocalDateTime threshold);
}
