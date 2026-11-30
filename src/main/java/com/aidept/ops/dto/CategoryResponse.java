package com.aidept.ops.dto;

import com.aidept.ops.entity.SystemCategory;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "系统分类响应对象")
public record CategoryResponse(
        @Schema(description = "分类ID") Long id,
        @Schema(description = "分类名称") String name,
        @Schema(description = "分类编码") String code,
        @Schema(description = "分类说明") String description,
        @Schema(description = "排序权重") Integer sortOrder,
        @Schema(description = "该分类下的系统数量") long systemCount,
        @Schema(description = "创建时间") LocalDateTime createdAt,
        @Schema(description = "更新时间") LocalDateTime updatedAt
) {
    public static CategoryResponse of(SystemCategory row, long count) {
        return new CategoryResponse(
                row.getId(), row.getName(), row.getCode(), row.getDescription(),
                row.getSortOrder(), count, row.getCreatedAt(), row.getUpdatedAt()
        );
    }
}
