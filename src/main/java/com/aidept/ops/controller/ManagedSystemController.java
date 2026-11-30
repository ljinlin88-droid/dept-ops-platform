package com.aidept.ops.controller;

import com.aidept.ops.common.ApiResponse;
import com.aidept.ops.common.SystemStatus;
import com.aidept.ops.dto.ManagedSystemDetailResponse;
import com.aidept.ops.dto.ManagedSystemRequest;
import com.aidept.ops.dto.ManagedSystemSummaryResponse;
import com.aidept.ops.service.ManagedSystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "被管系统台账管理", description = "部门长期运维系统的增删改查、分类筛选与关键词检索")
@RestController
@RequestMapping("/api/v1/systems")
public class ManagedSystemController {

    private final ManagedSystemService managedSystemService;

    public ManagedSystemController(ManagedSystemService managedSystemService) {
        this.managedSystemService = managedSystemService;
    }

    @Operation(summary = "查询被管系统列表（支持分类、状态、关键词及服务器IP搜索）")
    @GetMapping
    public ApiResponse<List<ManagedSystemSummaryResponse>> list(
            @Parameter(description = "系统分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "运行状态") @RequestParam(required = false) SystemStatus status,
            @Parameter(description = "模糊匹配系统名、编码、描述、负责人或服务器IP") @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.ok(managedSystemService.listSystems(categoryId, status, keyword));
    }

    @Operation(summary = "获取单个被管系统的完整运维档案")
    @GetMapping("/{id}")
    public ApiResponse<ManagedSystemDetailResponse> detail(
            @Parameter(description = "被管系统ID", example = "1") @PathVariable Long id) {
        return ApiResponse.ok(managedSystemService.getSystemDetail(id));
    }

    @Operation(summary = "录入新的被管系统")
    @PostMapping
    public ResponseEntity<ApiResponse<ManagedSystemDetailResponse>> create(
            @Valid @RequestBody ManagedSystemRequest request
    ) {
        ManagedSystemDetailResponse created = managedSystemService.createSystem(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created));
    }

    @Operation(summary = "更新指定被管系统的全部信息与附件绑定")
    @PutMapping("/{id}")
    public ApiResponse<ManagedSystemDetailResponse> update(
            @Parameter(description = "被管系统ID", example = "1") @PathVariable Long id,
            @Valid @RequestBody ManagedSystemRequest request
    ) {
        return ApiResponse.ok(managedSystemService.updateSystem(id, request));
    }

    @Operation(summary = "删除指定被管系统及关联部署与附件文件")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @Parameter(description = "被管系统ID", example = "1") @PathVariable Long id) {
        managedSystemService.deleteSystem(id);
        return ApiResponse.ok();
    }
}
