package com.smartquote.module.product.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.product.dto.ProductSaveReq;
import com.smartquote.module.product.entity.Product;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.vo.ProductDetailVO;
import com.smartquote.module.product.vo.ProductVO;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 商品 CRUD 与上下架服务。
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final int ENABLED = 1;
    private static final int DEFAULT_MIN_QTY = 1;
    private static final long MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_UNIT = "套";
    private static final TypeReference<Map<String, Object>> PARAMS_TYPE = new TypeReference<>() {
    };

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ObjectMapper objectMapper;

    public PageResult<ProductVO> page(String keyword, Long categoryId, BigDecimal minPrice,
                                      BigDecimal maxPrice, Integer status, long page, long size) {
        validateFilters(minPrice, maxPrice, status);
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Product> pageRequest = new Page<>(safePage, safeSize);
        productMapper.selectPage(pageRequest, Wrappers.<Product>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(Product::getCode, keyword)
                        .or()
                        .like(Product::getName, keyword))
                .eq(categoryId != null, Product::getCategoryId, categoryId)
                .ge(minPrice != null, Product::getBasePrice, minPrice)
                .le(maxPrice != null, Product::getBasePrice, maxPrice)
                .eq(status != null, Product::getStatus, status)
                .orderByDesc(Product::getId));

        Map<Long, String> categoryNames = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName));
        List<ProductVO> records = pageRequest.getRecords().stream()
                .map(product -> toVO(product, categoryNames.get(product.getCategoryId())))
                .toList();
        return new PageResult<>(records, pageRequest.getTotal(), safePage, safeSize);
    }

    public ProductDetailVO detail(Long id) {
        Product product = requireProduct(id);
        ProductCategory category = categoryMapper.selectById(product.getCategoryId());
        ProductDetailVO vo = new ProductDetailVO();
        copyToVO(product, category == null ? null : category.getName(), vo);
        if ("ADMIN".equals(UserContext.currentRole())) {
            vo.setCostPrice(product.getCostPrice());
        }
        vo.setParams(parseParams(product.getParams()));
        vo.setDescription(product.getDescription());
        vo.setVersion(product.getVersion());
        return vo;
    }

    @Transactional
    public Long create(ProductSaveReq request) {
        validateQuantities(request);
        ensureCategoryExists(request.getCategoryId());
        ensureCodeAvailable(request.getCode(), null);

        Product product = new Product();
        applyRequest(product, request);
        product.setStatus(request.getStatus() == null ? ENABLED : request.getStatus());
        product.setVersion(1);
        try {
            productMapper.insert(product);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "该商品编码已存在");
        }
        return product.getId();
    }

    @Transactional
    public void update(Long id, ProductSaveReq request) {
        Product product = requireProduct(id);
        validateQuantities(request);
        ensureCategoryExists(request.getCategoryId());
        ensureCodeAvailable(request.getCode(), id);

        applyRequest(product, request);
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }
        try {
            productMapper.updateById(product);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "该商品编码已存在");
        }
    }

    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireProduct(id);
        Product update = new Product();
        update.setId(id);
        update.setStatus(status);
        productMapper.updateById(update);
    }

    @Transactional
    public void delete(Long id) {
        requireProduct(id);
        productMapper.deleteById(id);
    }

    private Product requireProduct(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    private void ensureCategoryExists(Long categoryId) {
        ProductCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品分类不存在");
        }
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        Long count = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getCode, code)
                .ne(excludeId != null, Product::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该商品编码已存在");
        }
    }

    private void validateFilters(BigDecimal minPrice, BigDecimal maxPrice, Integer status) {
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "价格筛选不能小于 0");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最低价格不能高于最高价格");
        }
        if (status != null && status != 0 && status != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品状态只能是 0 或 1");
        }
    }

    private void validateQuantities(ProductSaveReq request) {
        int minQty = request.getMinQty() == null ? DEFAULT_MIN_QTY : request.getMinQty();
        if (request.getMaxQty() != null && request.getMaxQty() < minQty) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最大购买量不能小于最小购买量");
        }
    }

    private void applyRequest(Product product, ProductSaveReq request) {
        product.setCode(request.getCode());
        product.setCategoryId(request.getCategoryId());
        product.setName(request.getName());
        product.setUnit(StringUtils.hasText(request.getUnit()) ? request.getUnit() : DEFAULT_UNIT);
        product.setBasePrice(request.getBasePrice());
        product.setCostPrice(request.getCostPrice());
        product.setParams(writeParams(request.getParams()));
        product.setTags(request.getTags());
        product.setDescription(request.getDescription());
        product.setImageUrl(request.getImageUrl());
        product.setMinQty(request.getMinQty() == null ? DEFAULT_MIN_QTY : request.getMinQty());
        product.setMaxQty(request.getMaxQty());
    }

    private String writeParams(Map<String, Object> params) {
        if (params == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品参数格式错误");
        }
    }

    private Map<String, Object> parseParams(String params) {
        if (!StringUtils.hasText(params)) {
            return null;
        }
        try {
            return objectMapper.readValue(params, PARAMS_TYPE);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "商品参数数据异常");
        }
    }

    private ProductVO toVO(Product product, String categoryName) {
        ProductVO vo = new ProductVO();
        copyToVO(product, categoryName, vo);
        return vo;
    }

    private void copyToVO(Product product, String categoryName, ProductVO vo) {
        vo.setId(product.getId());
        vo.setCode(product.getCode());
        vo.setName(product.getName());
        vo.setCategoryId(product.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setUnit(product.getUnit());
        vo.setBasePrice(product.getBasePrice());
        vo.setTags(product.getTags());
        vo.setImageUrl(product.getImageUrl());
        vo.setMinQty(product.getMinQty());
        vo.setMaxQty(product.getMaxQty());
        vo.setStatus(product.getStatus());
    }
}
