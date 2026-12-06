package com.smartquote.module.quotation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.customer.mapper.OpportunityMapper;
import com.smartquote.module.product.entity.Product;
import com.smartquote.module.product.mapper.ProductMapper;
import com.smartquote.module.product.service.ProductService;
import com.smartquote.module.quotation.dto.QuotationItemSaveReq;
import com.smartquote.module.quotation.dto.QuotationSaveReq;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationVersion;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.vo.QuotationCompareVO;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationListItemVO;
import com.smartquote.module.quotation.vo.VersionDiffVO;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuotationServiceTest {

    @Mock
    private QuotationMapper quotationMapper;

    @Mock
    private QuotationItemMapper quotationItemMapper;

    @Mock
    private CustomerMapper customerMapper;

    @Mock
    private OpportunityMapper opportunityMapper;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private ProductService productService;

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private QuotationVersionService versionService;

    private QuotationService quotationService;
    private final List<QuotationItem> insertedItems = new ArrayList<>();
    private final AtomicReference<Quotation> insertedQuotation = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        if (TableInfoHelper.getTableInfo(QuotationItem.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                    QuotationItem.class);
        }
        quotationService = new QuotationService(quotationMapper, quotationItemMapper, customerMapper,
                opportunityMapper, productMapper, productService, sysUserMapper, new QuotationPricingService(),
                versionService);
        insertedItems.clear();
        insertedQuotation.set(null);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldCreateDraftWithCalculatedTotals() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        Product product = product(1, 10);
        when(productMapper.selectById(10L)).thenReturn(product);
        when(productService.resolvePrice(10L, 5)).thenReturn(new BigDecimal("100.00"));
        stubPersistence();
        when(sysUserMapper.selectById(5L)).thenReturn(user());

        QuotationDetailVO detail = quotationService.create(request(5, new BigDecimal("0.900")));

        ArgumentCaptor<Quotation> captor = ArgumentCaptor.forClass(Quotation.class);
        verify(quotationMapper).insert(captor.capture());
        Quotation saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo("DRAFT");
        assertThat(saved.getOwnerId()).isEqualTo(5L);
        assertThat(saved.getQuoteNo()).startsWith("Q").hasSize(13);
        assertThat(saved.getCurrentVersion()).isEqualTo(1);
        assertThat(detail.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getUnitPrice()).isEqualByComparingTo("90.00");
            assertThat(item.getSubtotal()).isEqualByComparingTo("450.00");
        });
        assertThat(detail.getTotalAmount()).isEqualByComparingTo("427.50");
        assertThat(detail.getFinalAmount()).isEqualByComparingTo("483.08");
    }

    @Test
    void shouldApplyTierPriceWithSpecRoundingToSubtotal() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(productMapper.selectById(10L)).thenReturn(product(1, 10));
        when(productService.resolvePrice(10L, 3)).thenReturn(new BigDecimal("33.33"));
        stubPersistence();
        when(sysUserMapper.selectById(5L)).thenReturn(user());

        QuotationDetailVO detail = quotationService.create(request(3, new BigDecimal("0.950")));

        assertThat(detail.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getUnitPrice()).isEqualByComparingTo("31.66");
            assertThat(item.getSubtotal()).isEqualByComparingTo("94.99");
        });
        assertThat(detail.getTotalAmount()).isEqualByComparingTo("90.24");
        assertThat(detail.getFinalAmount()).isEqualByComparingTo("101.97");
    }

    @Test
    void shouldRejectTaxRateAboveSpecMaximum() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        QuotationSaveReq request = request(1, BigDecimal.ONE);
        request.setTaxRate(new BigDecimal("0.301"));

        assertThatThrownBy(() -> quotationService.create(request))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).contains("0.000–0.300");
                });
        verify(quotationMapper, never()).insert(any(Quotation.class));
    }

    @Test
    void shouldRejectQtyOutOfRange() {
        loginAs(5L, "SALES");
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(productMapper.selectById(10L)).thenReturn(product(5, null));

        assertThatThrownBy(() -> quotationService.create(request(1, BigDecimal.ONE)))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).contains("不少于 5");
                });
        when(productMapper.selectById(10L)).thenReturn(product(1, 10));
        assertThatThrownBy(() -> quotationService.create(request(11, BigDecimal.ONE)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("1–10"));
        verify(quotationMapper, never()).insert(any(Quotation.class));
    }

    @Test
    void shouldForbidSalesUsingOthersCustomer() {
        loginAs(5L, "SALES");
        Customer other = customer();
        other.setOwnerId(6L);
        when(customerMapper.selectById(9L)).thenReturn(other);

        assertThatThrownBy(() -> quotationService.create(request(1, BigDecimal.ONE)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void shouldRejectEditWhenNotEditable() {
        loginAs(5L, "SALES");
        Quotation pending = quotation("PENDING");
        when(quotationMapper.selectById(100L)).thenReturn(pending);

        assertThatThrownBy(() -> quotationService.update(100L, request(1, BigDecimal.ONE)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(quotationMapper, never()).updateById(any(Quotation.class));
    }

    @Test
    void shouldRejectDeleteWhenNotDraft() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(100L)).thenReturn(quotation("APPROVED"));

        assertThatThrownBy(() -> quotationService.delete(100L))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo("仅草稿报价可删除");
                });
        verify(quotationMapper, never()).deleteById(anyLong());
    }

    @Test
    void shouldCopyIntoNewDraft() {
        loginAs(5L, "SALES");
        Quotation source = quotation("APPROVED");
        QuotationItem item = item();
        when(quotationMapper.selectById(anyLong())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            return id.equals(101L) ? insertedQuotation.get() : source;
        });
        when(quotationItemMapper.selectList(any())).thenReturn(List.of(item));
        String prefix = "Q" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        when(quotationMapper.selectMaxQuoteNo(any())).thenReturn(prefix + "0003");
        when(quotationMapper.insert(any(Quotation.class))).thenAnswer(invocation -> {
            Quotation quotation = invocation.getArgument(0);
            quotation.setId(101L);
            insertedQuotation.set(quotation);
            return 1;
        });
        when(quotationItemMapper.insert(any(QuotationItem.class))).thenAnswer(invocation -> {
            QuotationItem copied = invocation.getArgument(0);
            copied.setId(201L);
            insertedItems.add(copied);
            return 1;
        });
        when(sysUserMapper.selectById(5L)).thenReturn(user());

        QuotationDetailVO detail = quotationService.copy(100L);

        ArgumentCaptor<Quotation> captor = ArgumentCaptor.forClass(Quotation.class);
        verify(quotationMapper).insert(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("DRAFT");
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
        assertThat(captor.getValue().getQuoteNo()).isEqualTo(prefix + "0004");
        assertThat(captor.getValue().getTitle()).endsWith("（副本）");
        assertThat(detail.getItems()).hasSize(1);
        assertThat(detail.getFinalAmount()).isEqualByComparingTo(source.getFinalAmount());
    }

    @Test
    void shouldAddItemAndRecalculate() {
        loginAs(1L, "ADMIN");
        Quotation draft = quotation("DRAFT");
        draft.setDiscountRate(new BigDecimal("1.000"));
        draft.setTaxRate(BigDecimal.ZERO);
        when(quotationMapper.selectById(100L)).thenReturn(draft);
        when(quotationItemMapper.selectList(any())).thenReturn(List.of(item()));
        when(productMapper.selectById(10L)).thenReturn(product(1, 10));
        when(productService.resolvePrice(10L, 2)).thenReturn(new BigDecimal("50.00"));
        when(quotationItemMapper.insert(any(QuotationItem.class))).thenAnswer(invocation -> {
            QuotationItem added = invocation.getArgument(0);
            added.setId(202L);
            return 1;
        });

        quotationService.addItem(100L, itemRequest(2));

        verify(quotationMapper).updateById(any(Quotation.class));
        ArgumentCaptor<QuotationItem> itemCaptor = ArgumentCaptor.forClass(QuotationItem.class);
        verify(quotationItemMapper).insert(itemCaptor.capture());
        assertThat(itemCaptor.getValue().getSort()).isEqualTo(2);
        assertThat(itemCaptor.getValue().getSubtotal()).isEqualByComparingTo("100.00");
    }

    @Test
    void shouldRejectItemChangeOnNonDraft() {
        loginAs(1L, "ADMIN");
        when(quotationMapper.selectById(100L)).thenReturn(quotation("PENDING"));

        assertThatThrownBy(() -> quotationService.addItem(100L, itemRequest(1)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT));
        verify(quotationItemMapper, never()).insert(any(QuotationItem.class));
    }

    @Test
    void shouldScopeListToOwnerForSales() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectPageVO(any(Page.class), eq(5L), any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PageResult<QuotationListItemVO> result = quotationService.page(null, null, null,
                null, null, 1, 10);

        assertThat(result.getRecords()).isEmpty();
        verify(quotationMapper).selectPageVO(any(Page.class), eq(5L), any(), any(), any(), any(), any());
    }

    @Test
    void shouldCreateManualVersion() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(100L)).thenReturn(quotation("DRAFT"));
        when(quotationItemMapper.selectList(any())).thenReturn(List.of(item()));
        when(customerMapper.selectById(9L)).thenReturn(customer());
        VersionVO vo = new VersionVO();
        vo.setVersionNo(2);
        vo.setVersionType("MANUAL");
        when(versionService.snapshot(any(), anyList(), any(), eq("MANUAL"), eq("调整数量"))).thenReturn(vo);

        VersionVO result = quotationService.createVersion(100L, "调整数量");

        assertThat(result.getVersionNo()).isEqualTo(2);
        verify(versionService).snapshot(any(), anyList(), any(), eq("MANUAL"), eq("调整数量"));
    }

    @Test
    void shouldRejectCompareWithoutVersionNo() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(100L)).thenReturn(quotation("DRAFT"));

        assertThatThrownBy(() -> quotationService.compareVersions(100L, null, 2))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
        verify(versionService, never()).compare(any(), any());
    }

    @Test
    void shouldCompareVersions() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(100L)).thenReturn(quotation("DRAFT"));
        QuotationVersion from = new QuotationVersion();
        QuotationVersion to = new QuotationVersion();
        when(versionService.requireVersion(100L, 2)).thenReturn(from);
        when(versionService.requireVersion(100L, 3)).thenReturn(to);
        VersionDiffVO diff = new VersionDiffVO();
        diff.setFrom(2);
        diff.setTo(3);
        when(versionService.compare(from, to)).thenReturn(diff);

        VersionDiffVO result = quotationService.compareVersions(100L, 2, 3);

        assertThat(result.getFrom()).isEqualTo(2);
        assertThat(result.getTo()).isEqualTo(3);
    }

    @Test
    void shouldRollbackIntoNewDraftFromSnapshot() {
        loginAs(5L, "SALES");
        Quotation source = quotation("APPROVED");
        when(quotationMapper.selectById(anyLong())).thenAnswer(invocation -> {
            Long id = invocation.getArgument(0);
            return id.equals(102L) ? insertedQuotation.get() : source;
        });
        QuotationVersion version = new QuotationVersion();
        version.setVersionNo(2);
        when(versionService.requireVersion(100L, 2)).thenReturn(version);
        QuotationItem snapshotItem = item();
        snapshotItem.setId(null);
        when(versionService.parseRollback(version)).thenReturn(new QuotationVersionService.RollbackContent(
                "历史方案", 9L, new BigDecimal("0.950"), new BigDecimal("0.130"),
                new BigDecimal("475.00"), new BigDecimal("536.75"), LocalDate.of(2026, 12, 31),
                List.of(snapshotItem)));
        when(quotationMapper.selectMaxQuoteNo(any())).thenReturn(null);
        when(quotationMapper.insert(any(Quotation.class))).thenAnswer(invocation -> {
            Quotation quotation = invocation.getArgument(0);
            quotation.setId(102L);
            insertedQuotation.set(quotation);
            return 1;
        });
        when(quotationItemMapper.insert(any(QuotationItem.class))).thenAnswer(invocation -> {
            QuotationItem inserted = invocation.getArgument(0);
            inserted.setId(301L);
            insertedItems.add(inserted);
            return 1;
        });
        when(quotationItemMapper.selectList(any())).thenAnswer(invocation -> insertedItems);
        when(sysUserMapper.selectById(5L)).thenReturn(user());
        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(versionService.snapshot(any(), anyList(), any(), eq("MANUAL"), anyString()))
                .thenReturn(new VersionVO());

        QuotationDetailVO detail = quotationService.rollback(100L, 2);

        assertThat(detail.getId()).isEqualTo(102L);
        assertThat(detail.getStatus()).isEqualTo("DRAFT");
        assertThat(detail.getTitle()).isEqualTo("历史方案");
        assertThat(detail.getTotalAmount()).isEqualByComparingTo("475.00");
        assertThat(detail.getFinalAmount()).isEqualByComparingTo("536.75");
        assertThat(detail.getItems()).singleElement().satisfies(rollbackItem ->
                assertThat(rollbackItem.getSubtotal()).isEqualByComparingTo("500.00"));
        ArgumentCaptor<Quotation> captor = ArgumentCaptor.forClass(Quotation.class);
        verify(quotationMapper).insert(captor.capture());
        assertThat(captor.getValue().getCurrentVersion()).isEqualTo(0);
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
        verify(versionService).snapshot(any(), anyList(), any(), eq("MANUAL"),
                eq("回滚自 Q202612060001 v2"));
    }

    @Test
    void shouldCompareQuotationsWithItemDiffs() {
        loginAs(5L, "SALES");
        Quotation first = quotation("DRAFT");
        Quotation second = quotation("DRAFT");
        second.setId(101L);
        second.setQuoteNo("Q202612060002");
        when(quotationMapper.selectById(100L)).thenReturn(first);
        when(quotationMapper.selectById(101L)).thenReturn(second);

        QuotationItem firstChanged = itemWith(10L, 5, "500.00");
        QuotationItem secondChanged = itemWith(10L, 2, "200.00");
        QuotationItem firstSame = itemWith(12L, 1, "80.00");
        QuotationItem secondSame = itemWith(12L, 1, "80.00");
        QuotationItem onlySecond = itemWith(11L, 3, "150.00");
        when(quotationItemMapper.selectList(any())).thenReturn(
                List.of(firstChanged, firstSame), List.of(secondChanged, secondSame, onlySecond));

        QuotationCompareVO result = quotationService.compareQuotations(List.of(100L, 101L));

        assertThat(result.getQuotations()).hasSize(2);
        assertThat(result.getQuotations().get(0).getItemCount()).isEqualTo(2);
        assertThat(result.getQuotations().get(1).getItemCount()).isEqualTo(3);
        assertThat(result.getItems()).hasSize(3);

        QuotationCompareVO.CompareItemVO changed = result.getItems().get(0);
        assertThat(changed.getProductId()).isEqualTo(10L);
        assertThat(changed.getDifferent()).isTrue();
        assertThat(changed.getCells()).hasSize(2);
        assertThat(changed.getCells().get(0).getQty()).isEqualTo(5);
        assertThat(changed.getCells().get(1).getQty()).isEqualTo(2);
        assertThat(changed.getCells().get(0).getQuotationId()).isEqualTo(100L);
        assertThat(changed.getCells().get(1).getQuotationId()).isEqualTo(101L);

        assertThat(result.getItems().get(1).getDifferent()).isFalse();
        QuotationCompareVO.CompareItemVO added = result.getItems().get(2);
        assertThat(added.getProductId()).isEqualTo(11L);
        assertThat(added.getDifferent()).isTrue();
        assertThat(added.getCells().get(0).getPresent()).isFalse();
        assertThat(added.getCells().get(1).getPresent()).isTrue();
        assertThat(added.getCells().get(1).getSubtotal()).isEqualByComparingTo("150.00");
    }

    @Test
    void shouldRejectCompareWithInvalidCountOrDuplicates() {
        loginAs(1L, "ADMIN");
        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(100L)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("至少选择两份报价进行对比"));
        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(1L, 2L, 3L, 4L, 5L)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("最多同时对比四份报价"));
        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(100L, 100L)))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("对比报价不能重复"));
    }

    @Test
    void shouldRejectCrossCustomerCompare() {
        loginAs(1L, "ADMIN");
        Quotation first = quotation("DRAFT");
        Quotation second = quotation("DRAFT");
        second.setId(101L);
        second.setCustomerId(8L);
        when(quotationMapper.selectById(100L)).thenReturn(first);
        when(quotationMapper.selectById(101L)).thenReturn(second);

        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(100L, 101L)))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).isEqualTo("仅支持同一客户的报价对比");
                });
    }

    @Test
    void shouldFailCompareWhenQuotationNotAccessible() {
        loginAs(5L, "SALES");
        Quotation first = quotation("DRAFT");
        Quotation other = quotation("DRAFT");
        other.setId(101L);
        other.setQuoteNo("Q202612060002");
        other.setOwnerId(6L);
        when(quotationMapper.selectById(100L)).thenReturn(first);
        when(quotationMapper.selectById(101L)).thenReturn(other);

        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(100L, 101L)))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
                    assertThat(ex.getMessage()).contains("Q202612060002");
                });
        assertThatThrownBy(() -> quotationService.compareQuotations(List.of(100L, 999L)))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
                    assertThat(ex.getMessage()).contains("999");
                });
    }

    private void stubPersistence() {
        when(quotationMapper.selectMaxQuoteNo(any())).thenReturn(null);
        when(quotationMapper.insert(any(Quotation.class))).thenAnswer(invocation -> {
            Quotation quotation = invocation.getArgument(0);
            quotation.setId(100L);
            insertedQuotation.set(quotation);
            return 1;
        });
        when(quotationItemMapper.insert(any(QuotationItem.class))).thenAnswer(invocation -> {
            QuotationItem item = invocation.getArgument(0);
            item.setId((long) (insertedItems.size() + 1));
            insertedItems.add(item);
            return 1;
        });
        when(quotationMapper.selectById(100L)).thenAnswer(invocation -> insertedQuotation.get());
        when(quotationItemMapper.selectList(any())).thenAnswer(invocation -> insertedItems);
    }

    private void loginAs(Long userId, String role) {
        UserContext.set(new JwtUtil.JwtPayload(userId, "tester", role, "jti",
                Instant.now().plusSeconds(3600)));
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(9L);
        customer.setName("测试客户");
        customer.setOwnerId(5L);
        return customer;
    }

    private SysUser user() {
        SysUser user = new SysUser();
        user.setId(5L);
        user.setName("销售张三");
        return user;
    }

    private Product product(Integer minQty, Integer maxQty) {
        Product product = new Product();
        product.setId(10L);
        product.setName("体技能考核管理系统");
        product.setUnit("套");
        product.setStatus(1);
        product.setMinQty(minQty);
        product.setMaxQty(maxQty);
        return product;
    }

    private Quotation quotation(String status) {
        Quotation quotation = new Quotation();
        quotation.setId(100L);
        quotation.setQuoteNo("Q202612060001");
        quotation.setTitle("某支队体能考核方案");
        quotation.setCustomerId(9L);
        quotation.setStatus(status);
        quotation.setDiscountRate(new BigDecimal("1.000"));
        quotation.setTaxRate(BigDecimal.ZERO);
        quotation.setTotalAmount(new BigDecimal("500.00"));
        quotation.setFinalAmount(new BigDecimal("500.00"));
        quotation.setCurrentVersion(1);
        quotation.setOwnerId(5L);
        quotation.setUpdatedAt(LocalDateTime.now());
        return quotation;
    }

    private QuotationItem item() {
        QuotationItem item = new QuotationItem();
        item.setId(1L);
        item.setQuotationId(100L);
        item.setProductId(10L);
        item.setProductName("体技能考核管理系统");
        item.setUnit("套");
        item.setQty(5);
        item.setListPrice(new BigDecimal("100.00"));
        item.setDiscountRate(BigDecimal.ONE);
        item.setUnitPrice(new BigDecimal("100.00"));
        item.setSubtotal(new BigDecimal("500.00"));
        item.setSort(1);
        return item;
    }

    private QuotationItem itemWith(Long productId, int qty, String subtotal) {
        QuotationItem item = item();
        item.setProductId(productId);
        item.setProductName("商品" + productId);
        item.setQty(qty);
        item.setSubtotal(new BigDecimal(subtotal));
        return item;
    }

    private QuotationItemSaveReq itemRequest(int qty) {
        QuotationItemSaveReq request = new QuotationItemSaveReq();
        request.setProductId(10L);
        request.setQty(qty);
        request.setDiscountRate(BigDecimal.ONE);
        return request;
    }

    private QuotationSaveReq request(int qty, BigDecimal lineDiscount) {
        QuotationItemSaveReq item = itemRequest(qty);
        item.setDiscountRate(lineDiscount);
        QuotationSaveReq request = new QuotationSaveReq();
        request.setTitle(" 某支队体能考核方案 ");
        request.setCustomerId(9L);
        request.setDiscountRate(new BigDecimal("0.950"));
        request.setTaxRate(new BigDecimal("0.130"));
        request.setItems(List.of(item));
        return request;
    }
}
