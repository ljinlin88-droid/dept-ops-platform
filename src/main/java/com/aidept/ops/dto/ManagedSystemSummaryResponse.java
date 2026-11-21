package com.aidept.ops.dto;

import com.aidept.ops.common.PromoVideoType;
import com.aidept.ops.common.SystemStatus;

import java.time.LocalDateTime;

public record ManagedSystemSummaryResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String systemCode,
        String name,
        SystemStatus status,
        String summary,
        String devOwner,
        String opsOwner,
        int serverCount,
        String primaryIp,
        PromoVideoType promoVideoType,
        boolean hasVideo,
        int pptCount,
        int architectureCount,
        LocalDateTime updatedAt
) {
}
