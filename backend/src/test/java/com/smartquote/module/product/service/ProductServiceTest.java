package com.smartquote.module.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.smartquote.module.product.vo.ProductDetailVO;
import com.smartquote.module.product.vo.ProductVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductMapper productMapper;

    @Mock
    private ProductCategoryMapper categoryMapper;

    @Mock
    private ProductPriceTierMapper priceTierMapper;

    @Mock
    private ProductPriceHistoryMapper priceHistoryMapper;

    @Mock
    private SysUserMapper sysUserMapper;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productMapper, categoryMapper, priceTierMapper,
                priceHistoryMapper, sysUserMapper, new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldCreateProductWithDefaults() {
        ProductSaveReq request = request();
        request.setUnit(null);
        request.setMinQty(null);
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);
        when(productMapper.insert(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(88L);
            return 1;
        });

        Long id = productService.create(request);

        assertThat(id).isEqualTo(88L);
        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).insert(captor.capture());
        assertThat(captor.getValue().getUnit()).isEqualTo("套");
        assertThat(captor.getValue().getMinQty()).isEqualTo(1);
        assertThat(captor.getValue().getVersion()).isEqualTo(1);
        assertThat(captor.getValue().getParams()).contains("私有化");
    }

    @Test
    void shouldRejectDuplicateProductCode() {
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> productService.create(request()))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(ex.getMessage()).isEqualTo("该商品编码已存在");
                });
        verify(productMapper, never()).insert(any(Product.class));
    }

    @Test
    void shouldTranslateDatabaseUniqueConflict() {
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);
        when(productMapper.insert(any(Product.class))).thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> productService.create(request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    void shouldRejectUnknownCategory() {
        when(categoryMapper.selectById(1L)).thenReturn(null);

        assertThatThrownBy(() -> productService.create(request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldRejectInvalidQuantityRange() {
        ProductSaveReq request = request();
        request.setMinQty(10);
        request.setMaxQty(9);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldApplyOnShelfFilterForQuoteOptions() {
        when(productMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(categoryMapper.selectList(null)).thenReturn(List.of());

        PageResult<ProductVO> result = productService.page(
                null, null, null, null, 1, 1, 20);

        assertThat(result.getRecords()).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<Product>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(productMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("status");
        assertThat(captor.getValue().getParamNameValuePairs()).containsValue(1);
    }

    @Test
    void shouldRejectInvalidPriceRange() {
        assertThatThrownBy(() -> productService.page(
                null, null, new BigDecimal("20"), new BigDecimal("10"), null, 1, 10))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldUpdateProductStatus() {
        when(productMapper.selectById(9L)).thenReturn(product());

        productService.updateStatus(9L, 0);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(9L);
        assertThat(captor.getValue().getStatus()).isEqualTo(0);
    }

    @Test
    void shouldSoftDeleteProduct() {
        when(productMapper.selectById(9L)).thenReturn(product());

        productService.delete(9L);

        verify(productMapper).deleteById(9L);
    }

    @Test
    void shouldExposeCostPriceToAdmin() {
        when(productMapper.selectById(9L)).thenReturn(product());
        when(categoryMapper.selectById(1L)).thenReturn(category());
        loginAs("ADMIN");

        ProductDetailVO detail = productService.detail(9L);

        assertThat(detail.getCostPrice()).isEqualByComparingTo("50.00");
        assertThat(detail.getParams()).containsEntry("部署方式", "私有化");
    }

    @Test
    void shouldMaskCostPriceFromViewer() {
        when(productMapper.selectById(9L)).thenReturn(product());
        when(categoryMapper.selectById(1L)).thenReturn(category());
        loginAs("VIEWER");

        ProductDetailVO detail = productService.detail(9L);

        assertThat(detail.getCostPrice()).isNull();
    }

    @Test
    void shouldRejectOverlappingPriceTiers() {
        ProductSaveReq request = request();
        request.setPriceTiers(List.of(tier(1, 10, "100.00"), tier(10, 20, "90.00")));
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).contains("重叠");
                });
        verify(productMapper, never()).insert(any(Product.class));
    }

    @Test
    void shouldRejectTierEndBelowStart() {
        ProductSaveReq request = request();
        request.setPriceTiers(List.of(tier(5, 4, "100.00")));
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldSavePriceTiersWhenCreatingProduct() {
        ProductSaveReq request = request();
        request.setPriceTiers(List.of(tier(1, 4, "100.00"), tier(5, null, "90.00")));
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);
        when(productMapper.insert(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(88L);
            return 1;
        });

        productService.create(request);

        ArgumentCaptor<ProductPriceTier> captor = ArgumentCaptor.forClass(ProductPriceTier.class);
        verify(priceTierMapper, times(2)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(ProductPriceTier::getProductId).containsOnly(88L);
        assertThat(captor.getAllValues()).extracting(ProductPriceTier::getMinQty).containsExactly(1, 5);
    }

    @Test
    void shouldMatchPriceTierBoundaries() {
        when(productMapper.selectById(9L)).thenReturn(product());
        when(priceTierMapper.selectList(any())).thenReturn(List.of(
                tierEntity(1, 4, "100.00"),
                tierEntity(5, 19, "90.00"),
                tierEntity(20, null, "80.00")));

        assertThat(productService.resolvePrice(9L, 1)).isEqualByComparingTo("100.00");
        assertThat(productService.resolvePrice(9L, 4)).isEqualByComparingTo("100.00");
        assertThat(productService.resolvePrice(9L, 5)).isEqualByComparingTo("90.00");
        assertThat(productService.resolvePrice(9L, 19)).isEqualByComparingTo("90.00");
        assertThat(productService.resolvePrice(9L, 20)).isEqualByComparingTo("80.00");
        assertThat(productService.resolvePrice(9L, 1000)).isEqualByComparingTo("80.00");
    }

    @Test
    void shouldFallBackToBasePriceWhenNoTierMatches() {
        when(productMapper.selectById(9L)).thenReturn(product());
        when(priceTierMapper.selectList(any())).thenReturn(List.of(tierEntity(10, 19, "90.00")));

        assertThat(productService.resolvePrice(9L, 5)).isEqualByComparingTo("100.00");
    }

    @Test
    void shouldRejectNonPositiveQuantityWhenResolvingPrice() {
        assertThatThrownBy(() -> productService.resolvePrice(9L, 0))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldIncrementVersionAndRecordHistoryWhenBasePriceChanges() {
        Product existing = product();
        when(productMapper.selectById(9L)).thenReturn(existing);
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);
        loginAs("ADMIN");

        ProductSaveReq request = request();
        request.setBasePrice(new BigDecimal("120.00"));
        productService.update(9L, request);

        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(productCaptor.capture());
        assertThat(productCaptor.getValue().getVersion()).isEqualTo(2);

        ArgumentCaptor<ProductPriceHistory> historyCaptor = ArgumentCaptor.forClass(ProductPriceHistory.class);
        verify(priceHistoryMapper).insert(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOldPrice()).isEqualByComparingTo("100.00");
        assertThat(historyCaptor.getValue().getNewPrice()).isEqualByComparingTo("120.00");
        assertThat(historyCaptor.getValue().getOperatorId()).isEqualTo(1L);
    }

    @Test
    void shouldKeepVersionWhenPriceUnchanged() {
        Product existing = product();
        when(productMapper.selectById(9L)).thenReturn(existing);
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);

        productService.update(9L, request());

        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(productCaptor.capture());
        assertThat(productCaptor.getValue().getVersion()).isEqualTo(1);
        verify(priceHistoryMapper, never()).insert(any(ProductPriceHistory.class));
    }

    @Test
    void shouldReplaceTiersAndBumpVersionWhenTiersChange() {
        Product existing = product();
        when(productMapper.selectById(9L)).thenReturn(existing);
        when(categoryMapper.selectById(1L)).thenReturn(category());
        when(productMapper.selectCount(any())).thenReturn(0L);
        when(priceTierMapper.selectList(any())).thenReturn(List.of(tierEntity(1, 4, "100.00")));

        ProductSaveReq request = request();
        request.setPriceTiers(List.of(tier(1, 4, "100.00"), tier(5, null, "90.00")));
        productService.update(9L, request);

        verify(priceTierMapper).delete(any());
        verify(priceTierMapper, times(2)).insert(any(ProductPriceTier.class));
        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateById(productCaptor.capture());
        assertThat(productCaptor.getValue().getVersion()).isEqualTo(2);
        verify(priceHistoryMapper, never()).insert(any(ProductPriceHistory.class));
    }

    @Test
    void shouldReturnPriceHistoryWithOperatorName() {
        ProductPriceHistory history = new ProductPriceHistory();
        history.setProductId(9L);
        history.setOldPrice(new BigDecimal("100.00"));
        history.setNewPrice(new BigDecimal("120.00"));
        history.setOperatorId(1L);
        history.setReason("商品编辑改价");
        history.setCreatedAt(LocalDateTime.of(2026, 12, 6, 10, 0));
        when(productMapper.selectById(9L)).thenReturn(product());
        when(priceHistoryMapper.selectList(any())).thenReturn(List.of(history));
        SysUser admin = new SysUser();
        admin.setId(1L);
        admin.setName("管理员");
        when(sysUserMapper.selectByIds(any())).thenReturn(List.of(admin));

        List<PriceHistoryVO> result = productService.priceHistory(9L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOperatorName()).isEqualTo("管理员");
        assertThat(result.get(0).getNewPrice()).isEqualByComparingTo("120.00");
    }

    private PriceTierReq tier(Integer minQty, Integer maxQty, String price) {
        PriceTierReq tier = new PriceTierReq();
        tier.setMinQty(minQty);
        tier.setMaxQty(maxQty);
        tier.setPrice(new BigDecimal(price));
        return tier;
    }

    private ProductPriceTier tierEntity(Integer minQty, Integer maxQty, String price) {
        ProductPriceTier tier = new ProductPriceTier();
        tier.setProductId(9L);
        tier.setMinQty(minQty);
        tier.setMaxQty(maxQty);
        tier.setPrice(new BigDecimal(price));
        return tier;
    }

    private void loginAs(String role) {
        UserContext.set(new JwtUtil.JwtPayload(1L, "tester", role, "jti", Instant.now().plusSeconds(3600)));
    }

    private ProductCategory category() {
        ProductCategory category = new ProductCategory();
        category.setId(1L);
        category.setName("软件系统");
        return category;
    }

    private Product product() {
        Product product = new Product();
        product.setId(9L);
        product.setCode("P-TEST-001");
        product.setCategoryId(1L);
        product.setName("测试商品");
        product.setBasePrice(new BigDecimal("100.00"));
        product.setCostPrice(new BigDecimal("50.00"));
        product.setParams("{\"部署方式\":\"私有化\"}");
        product.setVersion(1);
        return product;
    }

    private ProductSaveReq request() {
        ProductSaveReq request = new ProductSaveReq();
        request.setCode("P-TEST-001");
        request.setCategoryId(1L);
        request.setName("测试商品");
        request.setUnit("套");
        request.setBasePrice(new BigDecimal("100.00"));
        request.setCostPrice(new BigDecimal("50.00"));
        request.setParams(Map.of("部署方式", "私有化"));
        request.setMinQty(1);
        request.setMaxQty(10);
        request.setStatus(1);
        return request;
    }
}
