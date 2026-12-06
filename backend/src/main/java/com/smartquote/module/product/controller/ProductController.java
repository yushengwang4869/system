package com.smartquote.module.product.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.product.dto.ProductSaveReq;
import com.smartquote.module.product.dto.ProductStatusReq;
import com.smartquote.module.product.service.ProductImportService;
import com.smartquote.module.product.service.ProductService;
import com.smartquote.module.product.vo.ImportResultVO;
import com.smartquote.module.product.vo.PriceHistoryVO;
import com.smartquote.module.product.vo.ProductDetailVO;
import com.smartquote.module.product.vo.ProductVO;
import com.smartquote.security.RequirePermission;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品管理接口。
 */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@RequirePermission("product:view")
public class ProductController {

    private final ProductService productService;
    private final ProductImportService productImportService;

    @GetMapping
    public Result<PageResult<ProductVO>> page(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Long categoryId,
                                              @RequestParam(required = false) BigDecimal minPrice,
                                              @RequestParam(required = false) BigDecimal maxPrice,
                                              @RequestParam(required = false) Integer status,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        return Result.ok(productService.page(keyword, categoryId, minPrice, maxPrice, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<ProductDetailVO> detail(@PathVariable Long id) {
        return Result.ok(productService.detail(id));
    }

    @GetMapping("/{id}/price-history")
    public Result<List<PriceHistoryVO>> priceHistory(@PathVariable Long id) {
        return Result.ok(productService.priceHistory(id));
    }

    @PostMapping
    @RequirePermission("product:create")
    @OperLog(module = "商品管理", action = "新增商品")
    public Result<Long> create(@Valid @RequestBody ProductSaveReq request) {
        return Result.ok(productService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("product:update")
    @OperLog(module = "商品管理", action = "编辑商品")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ProductSaveReq request) {
        productService.update(id, request);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("product:delete")
    @OperLog(module = "商品管理", action = "删除商品")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    @RequirePermission("product:update")
    @OperLog(module = "商品管理", action = "商品上下架")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody ProductStatusReq request) {
        productService.updateStatus(id, request.getStatus());
        return Result.ok();
    }

    @PostMapping("/import")
    @RequirePermission("product:import")
    @OperLog(module = "商品管理", action = "导入商品")
    public Result<ImportResultVO> importProducts(@RequestParam("file") MultipartFile file) {
        return Result.ok(productImportService.importProducts(file));
    }

    @GetMapping("/export-template")
    @RequirePermission("product:export")
    public void exportTemplate(HttpServletResponse response) {
        productImportService.writeTemplate(response);
    }
}
