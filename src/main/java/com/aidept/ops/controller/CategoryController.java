package com.aidept.ops.controller;

import com.aidept.ops.common.ApiResponse;
import com.aidept.ops.dto.CategoryRequest;
import com.aidept.ops.dto.CategoryResponse;
import com.aidept.ops.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "系统分类管理", description = "维护运维系统的业务分类，用于侧边栏按分类浏览")
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService service;

    public CategoryController(CategoryService service) {
        this.service = service;
    }

    @Operation(summary = "查询全部分类列表（含各分类下系统数量）")
    @GetMapping
    public ApiResponse<List<CategoryResponse>> list() {
        return ApiResponse.ok(service.listCategories());
    }

    @Operation(summary = "新增系统分类")
    @PostMapping
    public ResponseEntity<ApiResponse<CategoryResponse>> create(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(service.createCategory(request)));
    }

    @Operation(summary = "修改系统分类")
    @PutMapping("/{id}")
    public ApiResponse<CategoryResponse> update(
            @Parameter(description = "系统分类ID", example = "1") @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request) {
        return ApiResponse.ok(service.updateCategory(id, request));
    }

    @Operation(summary = "删除系统分类（存在关联系统时拒绝删除）")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @Parameter(description = "系统分类ID", example = "1") @PathVariable Long id) {
        service.deleteCategory(id);
        return ApiResponse.ok();
    }
}
