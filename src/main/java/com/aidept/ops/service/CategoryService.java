package com.aidept.ops.service;

import com.aidept.ops.common.BusinessException;
import com.aidept.ops.dto.CategoryRequest;
import com.aidept.ops.dto.CategoryResponse;
import com.aidept.ops.entity.SystemCategory;
import com.aidept.ops.repository.ManagedSystemRepository;
import com.aidept.ops.repository.SystemCategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class CategoryService {

    private final SystemCategoryRepository categoryRepository;
    private final ManagedSystemRepository managedSystemRepository;

    public CategoryService(SystemCategoryRepository categoryRepository,
                           ManagedSystemRepository managedSystemRepository) {
        this.categoryRepository = categoryRepository;
        this.managedSystemRepository = managedSystemRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(row -> CategoryResponse.of(row, managedSystemRepository.countByCategoryId(row.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SystemCategory getEntity(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "分类不存在，编号=" + id));
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest req) {
        String name = req.name().trim();
        String code = (req.code() == null || req.code().isBlank())
                ? "CAT_" + Long.toHexString(System.nanoTime()).toUpperCase(Locale.ROOT)
                : req.code().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByName(name)) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称重复：" + name);
        }
        if (categoryRepository.existsByCode(code)) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类编码重复：" + code);
        }
        SystemCategory row = new SystemCategory();
        row.setName(name);
        row.setCode(code);
        row.setDescription(req.description() != null && !req.description().isBlank() ? req.description().trim() : null);
        row.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        return CategoryResponse.of(categoryRepository.save(row), 0L);
    }

    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest req) {
        SystemCategory row = getEntity(id);
        String name = req.name().trim();
        String code = (req.code() == null || req.code().isBlank())
                ? row.getCode()
                : req.code().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByNameAndIdNot(name, id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称重复：" + name);
        }
        if (categoryRepository.existsByCodeAndIdNot(code, id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类编码重复：" + code);
        }
        row.setName(name);
        row.setCode(code);
        row.setDescription(req.description() != null && !req.description().isBlank() ? req.description().trim() : null);
        if (req.sortOrder() != null) {
            row.setSortOrder(req.sortOrder());
        }
        SystemCategory saved = categoryRepository.save(row);
        return CategoryResponse.of(saved, managedSystemRepository.countByCategoryId(id));
    }

    @Transactional
    public void deleteCategory(Long id) {
        SystemCategory row = getEntity(id);
        long linked = managedSystemRepository.countByCategoryId(id);
        if (linked > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "该分类下仍有 " + linked + " 套系统，无法删除");
        }
        categoryRepository.delete(row);
    }
}
