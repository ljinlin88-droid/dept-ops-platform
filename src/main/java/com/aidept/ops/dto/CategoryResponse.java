package com.aidept.ops.dto;

import com.aidept.ops.entity.SystemCategory;

import java.time.LocalDateTime;

public record CategoryResponse(
        Long id,
        String name,
        String code,
        String description,
        Integer sortOrder,
        long systemCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static CategoryResponse of(SystemCategory row, long count) {
        return new CategoryResponse(
                row.getId(), row.getName(), row.getCode(), row.getDescription(),
                row.getSortOrder(), count, row.getCreatedAt(), row.getUpdatedAt()
        );
    }
}
