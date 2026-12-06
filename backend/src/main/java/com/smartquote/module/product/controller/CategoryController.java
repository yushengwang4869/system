package com.smartquote.module.product.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.Result;
import com.smartquote.module.product.dto.CategorySaveReq;
import com.smartquote.module.product.service.CategoryService;
import com.smartquote.module.product.vo.CategoryVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品分类树接口。
 */
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
@RequirePermission("product:view")
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<CategoryVO>> tree() {
        return Result.ok(categoryService.tree());
    }

    @PostMapping
    @RequirePermission("product:category")
    @OperLog(module = "商品管理", action = "新增分类")
    public Result<Long> create(@Valid @RequestBody CategorySaveReq request) {
        return Result.ok(categoryService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("product:category")
    @OperLog(module = "商品管理", action = "编辑分类")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveReq request) {
        categoryService.update(id, request);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("product:category")
    @OperLog(module = "商品管理", action = "删除分类")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}
