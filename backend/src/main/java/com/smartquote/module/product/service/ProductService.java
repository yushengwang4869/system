package com.smartquote.module.product.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.product.dto.PriceTierReq;
import com.smartquote.module.product.dto.ProductSaveReq;
import com.smartquote.module.product.entity.Product;
import com.smartquote.module.product.entity.ProductCategory;
import com.smartquote.module.product.entity.ProductPriceHistory;
import com.smartquote.module.product.entity.ProductPriceTier;
import com.smartquote.module.product.mapper.ProductCategoryMapper;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.mapper.ProductPriceHistoryMapper;
import com.smartquote.module.product.mapper.ProductPriceTierMapper;
import com.smartquote.module.product.vo.PriceHistoryVO;
import com.smartquote.module.product.vo.PriceTierVO;
import com.smartquote.module.product.vo.ProductDetailVO;
import com.smartquote.module.product.vo.ProductVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 商品 CRUD、上下架、阶梯价与价格历史服务。
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private static final int ENABLED = 1;
    private static final int DEFAULT_MIN_QTY = 1;
    private static final long MAX_PAGE_SIZE = 100;
    private static final String DEFAULT_UNIT = "套";
    private static final String PRICE_CHANGE_REASON = "商品编辑改价";
    private static final TypeReference<Map<String, Object>> PARAMS_TYPE = new TypeReference<>() {
    };

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ProductPriceTierMapper priceTierMapper;
    private final ProductPriceHistoryMapper priceHistoryMapper;
    private final SysUserMapper sysUserMapper;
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
        vo.setPriceTiers(listTiers(id).stream().map(this::toTierVO).toList());
        return vo;
    }

    public List<PriceHistoryVO> priceHistory(Long id) {
        requireProduct(id);
        List<ProductPriceHistory> histories = priceHistoryMapper.selectList(
                Wrappers.<ProductPriceHistory>lambdaQuery()
                        .eq(ProductPriceHistory::getProductId, id)
                        .orderByDesc(ProductPriceHistory::getCreatedAt)
                        .orderByDesc(ProductPriceHistory::getId));
        Map<Long, String> operatorNames = resolveOperatorNames(histories);
        return histories.stream().map(history -> {
            PriceHistoryVO vo = new PriceHistoryVO();
            vo.setOldPrice(history.getOldPrice());
            vo.setNewPrice(history.getNewPrice());
            vo.setOperatorName(operatorNames.get(history.getOperatorId()));
            vo.setReason(history.getReason());
            vo.setCreatedAt(history.getCreatedAt());
            return vo;
        }).toList();
    }

    /**
     * 阶梯价匹配：命中 minQty <= qty <= maxQty 的区间价，无匹配取基础价。
     */
    public BigDecimal resolvePrice(Long productId, int qty) {
        if (qty < 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "数量必须大于 0");
        }
        Product product = requireProduct(productId);
        return listTiers(productId).stream()
                .filter(tier -> qty >= tier.getMinQty()
                        && (tier.getMaxQty() == null || qty <= tier.getMaxQty()))
                .map(ProductPriceTier::getPrice)
                .findFirst()
                .orElse(product.getBasePrice());
    }

    @Transactional
    public Long create(ProductSaveReq request) {
        validateQuantities(request);
        ensureCategoryExists(request.getCategoryId());
        ensureCodeAvailable(request.getCode(), null);
        List<PriceTierReq> tiers = normalizeTiers(request.getPriceTiers());

        Product product = new Product();
        applyRequest(product, request);
        product.setStatus(request.getStatus() == null ? ENABLED : request.getStatus());
        product.setVersion(1);
        try {
            productMapper.insert(product);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "该商品编码已存在");
        }
        saveTiers(product.getId(), tiers);
        return product.getId();
    }

    @Transactional
    public void update(Long id, ProductSaveReq request) {
        Product product = requireProduct(id);
        validateQuantities(request);
        ensureCategoryExists(request.getCategoryId());
        ensureCodeAvailable(request.getCode(), id);

        BigDecimal oldBasePrice = product.getBasePrice();
        boolean basePriceChanged = oldBasePrice.compareTo(request.getBasePrice()) != 0;
        boolean tiersChanged = request.getPriceTiers() != null
                && !sameTiers(listTiers(id), normalizeTiers(request.getPriceTiers()));

        applyRequest(product, request);
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }
        if (basePriceChanged || tiersChanged) {
            product.setVersion(product.getVersion() + 1);
        }
        try {
            productMapper.updateById(product);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.DUPLICATE, "该商品编码已存在");
        }
        if (request.getPriceTiers() != null) {
            replaceTiers(id, normalizeTiers(request.getPriceTiers()));
        }
        if (basePriceChanged) {
            savePriceHistory(id, oldBasePrice, request.getBasePrice());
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

    /**
     * 校验阶梯价区间并返回按起始数量升序的副本；允许区间之间存在空档，但不允许重叠。
     */
    private List<PriceTierReq> normalizeTiers(List<PriceTierReq> tiers) {
        if (tiers == null || tiers.isEmpty()) {
            return List.of();
        }
        List<PriceTierReq> sorted = new ArrayList<>(tiers);
        sorted.sort(Comparator.comparing(PriceTierReq::getMinQty));
        for (int i = 0; i < sorted.size(); i++) {
            PriceTierReq tier = sorted.get(i);
            if (tier.getMaxQty() != null && tier.getMaxQty() < tier.getMinQty()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "阶梯价结束数量不能小于起始数量");
            }
            if (i > 0) {
                PriceTierReq previous = sorted.get(i - 1);
                if (previous.getMaxQty() == null || previous.getMaxQty() >= tier.getMinQty()) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "阶梯价区间不能重叠");
                }
            }
        }
        return sorted;
    }

    private List<ProductPriceTier> listTiers(Long productId) {
        return priceTierMapper.selectList(Wrappers.<ProductPriceTier>lambdaQuery()
                .eq(ProductPriceTier::getProductId, productId)
                .orderByAsc(ProductPriceTier::getMinQty));
    }

    private void saveTiers(Long productId, List<PriceTierReq> tiers) {
        for (PriceTierReq tierReq : tiers) {
            ProductPriceTier tier = new ProductPriceTier();
            tier.setProductId(productId);
            tier.setMinQty(tierReq.getMinQty());
            tier.setMaxQty(tierReq.getMaxQty());
            tier.setPrice(tierReq.getPrice());
            priceTierMapper.insert(tier);
        }
    }

    private void replaceTiers(Long productId, List<PriceTierReq> tiers) {
        priceTierMapper.delete(Wrappers.<ProductPriceTier>lambdaQuery()
                .eq(ProductPriceTier::getProductId, productId));
        saveTiers(productId, tiers);
    }

    private boolean sameTiers(List<ProductPriceTier> existing, List<PriceTierReq> incoming) {
        if (existing.size() != incoming.size()) {
            return false;
        }
        for (int i = 0; i < existing.size(); i++) {
            ProductPriceTier current = existing.get(i);
            PriceTierReq target = incoming.get(i);
            if (!Objects.equals(current.getMinQty(), target.getMinQty())
                    || !Objects.equals(current.getMaxQty(), target.getMaxQty())
                    || current.getPrice().compareTo(target.getPrice()) != 0) {
                return false;
            }
        }
        return true;
    }

    private void savePriceHistory(Long productId, BigDecimal oldPrice, BigDecimal newPrice) {
        Long operatorId = UserContext.currentUserId();
        ProductPriceHistory history = new ProductPriceHistory();
        history.setProductId(productId);
        history.setOldPrice(oldPrice);
        history.setNewPrice(newPrice);
        history.setOperatorId(operatorId == null ? 0L : operatorId);
        history.setReason(PRICE_CHANGE_REASON);
        priceHistoryMapper.insert(history);
    }

    private Map<Long, String> resolveOperatorNames(List<ProductPriceHistory> histories) {
        List<Long> operatorIds = histories.stream()
                .map(ProductPriceHistory::getOperatorId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (operatorIds.isEmpty()) {
            return Map.of();
        }
        return sysUserMapper.selectByIds(operatorIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getName));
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

    private PriceTierVO toTierVO(ProductPriceTier tier) {
        PriceTierVO vo = new PriceTierVO();
        vo.setMinQty(tier.getMinQty());
        vo.setMaxQty(tier.getMaxQty());
        vo.setPrice(tier.getPrice());
        return vo;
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
