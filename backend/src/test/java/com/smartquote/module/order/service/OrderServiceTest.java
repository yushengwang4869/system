package com.smartquote.module.order.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.order.entity.BizOrder;
import com.smartquote.module.order.entity.BizOrderItem;
import com.smartquote.module.order.mapper.BizOrderItemMapper;
import com.smartquote.module.order.mapper.BizOrderMapper;
import com.smartquote.module.order.vo.OrderDetailVO;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationVersion;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.service.QuotationVersionService;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private BizOrderMapper orderMapper;
    @Mock
    private BizOrderItemMapper orderItemMapper;
    @Mock
    private QuotationMapper quotationMapper;
    @Mock
    private QuotationItemMapper quotationItemMapper;
    @Mock
    private CustomerMapper customerMapper;
    @Mock
    private QuotationVersionService versionService;
    @Mock
    private NotificationService notificationService;

    private OrderService orderService;
    private final AtomicReference<BizOrder> insertedOrder = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        initTable(BizOrder.class);
        initTable(BizOrderItem.class);
        initTable(QuotationItem.class);
        orderService = new OrderService(orderMapper, orderItemMapper, quotationMapper, quotationItemMapper,
                customerMapper, versionService, notificationService);
        insertedOrder.set(null);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldConvertApprovedQuotationUsingOrderSnapshot() {
        loginAs(5L, "SALES");
        Quotation quotation = quotation(20L, 5L, "APPROVED");
        when(quotationMapper.selectById(20L)).thenReturn(quotation);
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(quotationItemMapper.selectList(any())).thenReturn(List.of(quotationItem()));

        VersionVO version = new VersionVO();
        version.setId(1L);
        version.setVersionNo(3);
        when(versionService.snapshot(eq(quotation), anyList(), any(), eq("ORDER"), anyString()))
                .thenReturn(version);
        QuotationVersion orderVersion = new QuotationVersion();
        orderVersion.setId(33L);
        orderVersion.setQuotationId(20L);
        orderVersion.setVersionNo(3);
        when(versionService.requireVersion(20L, 3)).thenReturn(orderVersion);
        when(versionService.parseRollback(orderVersion)).thenReturn(new QuotationVersionService.RollbackContent(
                "某支队体能考核方案", 9L, new BigDecimal("0.950"), new BigDecimal("0.130"),
                new BigDecimal("100.00"), new BigDecimal("113.00"), LocalDate.of(2026, 12, 31),
                List.of(quotationItem())));

        when(customerMapper.selectById(9L)).thenReturn(customer());
        when(orderMapper.selectMaxOrderNo(anyString())).thenReturn(null);
        doAnswer(invocation -> {
            BizOrder order = invocation.getArgument(0);
            order.setId(77L);
            insertedOrder.set(order);
            return 1;
        }).when(orderMapper).insert(any(BizOrder.class));
        when(orderMapper.selectById(77L)).thenAnswer(invocation -> insertedOrder.get());

        BizOrderItem persistedItem = new BizOrderItem();
        persistedItem.setId(1L);
        persistedItem.setOrderId(77L);
        persistedItem.setProductId(10L);
        persistedItem.setProductName("体技能考核管理系统");
        persistedItem.setUnit("套");
        persistedItem.setQty(2);
        persistedItem.setUnitPrice(new BigDecimal("95.00"));
        persistedItem.setSubtotal(new BigDecimal("190.00"));
        when(orderItemMapper.selectList(any())).thenReturn(List.of(persistedItem));

        OrderDetailVO detail = orderService.convert(20L, " 请尽快发货 ");

        assertThat(quotation.getStatus()).isEqualTo("CONVERTED");
        BizOrder order = insertedOrder.get();
        assertThat(order.getOrderNo()).startsWith("O");
        assertThat(order.getQuotationVersionId()).isEqualTo(33L);
        assertThat(order.getStatus()).isEqualTo("PENDING");
        assertThat(order.getTotalAmount()).isEqualByComparingTo("113.00");
        assertThat(order.getRemark()).isEqualTo("请尽快发货");
        assertThat(order.getCreatedBy()).isEqualTo(5L);
        assertThat(detail.getOrderNo()).isEqualTo(order.getOrderNo());
        assertThat(detail.getItems()).hasSize(1);
        assertThat(detail.getStatusTimeline()).singleElement()
                .satisfies(node -> assertThat(node.getStatus()).isEqualTo("PENDING"));
        verify(notificationService).create(eq(5L), eq("报价已转订单"), contains("已生成订单"),
                eq("SYSTEM"), eq("ORDER"), eq(77L));
    }

    @Test
    void shouldRejectConvertWhenQuotationNotApproved() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(20L)).thenReturn(quotation(20L, 5L, "PENDING"));

        assertThatThrownBy(() -> orderService.convert(20L, null))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).contains("审批通过");
                });
        verify(versionService, never()).snapshot(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void shouldRejectSecondActiveOrderForSameQuotation() {
        loginAs(5L, "SALES");
        when(quotationMapper.selectById(20L)).thenReturn(quotation(20L, 5L, "APPROVED"));
        when(orderMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> orderService.convert(20L, null))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).contains("未取消订单");
                });
    }

    @Test
    void shouldRejectIllegalStatusTransition() {
        loginAs(5L, "SALES");
        when(orderMapper.selectById(10L)).thenReturn(order(10L, 5L, "PENDING"));

        assertThatThrownBy(() -> orderService.updateStatus(10L, "COMPLETED", null))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.STATE_CONFLICT);
                    assertThat(ex.getMessage()).contains("不允许");
                });
        verify(orderMapper, never()).update(any(), any());
    }

    @Test
    void shouldUpdateStatusWhenTransitionAllowed() {
        loginAs(5L, "SALES");
        when(orderMapper.selectById(10L)).thenReturn(order(10L, 5L, "PENDING"));
        when(orderMapper.update(any(), any())).thenReturn(1);

        orderService.updateStatus(10L, "CONFIRMED", "已联系客户");

        verify(orderMapper).update(any(), any());
    }

    @Test
    void shouldForbidSalesAccessingOthersOrder() {
        loginAs(5L, "SALES");
        when(orderMapper.selectById(10L)).thenReturn(order(10L, 6L, "PENDING"));

        assertThatThrownBy(() -> orderService.detail(10L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    private void loginAs(Long userId, String role) {
        UserContext.set(new JwtUtil.JwtPayload(userId, "user" + userId, role, "jti", Instant.now().plusSeconds(60)));
    }

    private void initTable(Class<?> entity) {
        if (TableInfoHelper.getTableInfo(entity) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), entity);
        }
    }

    private Quotation quotation(Long id, Long ownerId, String status) {
        Quotation quotation = new Quotation();
        quotation.setId(id);
        quotation.setQuoteNo("Q20261204000001");
        quotation.setTitle("某支队体能考核方案");
        quotation.setCustomerId(9L);
        quotation.setOwnerId(ownerId);
        quotation.setStatus(status);
        quotation.setDiscountRate(new BigDecimal("0.950"));
        quotation.setTaxRate(new BigDecimal("0.130"));
        quotation.setTotalAmount(new BigDecimal("100.00"));
        quotation.setFinalAmount(new BigDecimal("113.00"));
        quotation.setCurrentVersion(2);
        return quotation;
    }

    private QuotationItem quotationItem() {
        QuotationItem item = new QuotationItem();
        item.setProductId(10L);
        item.setProductName("体技能考核管理系统");
        item.setUnit("套");
        item.setQty(2);
        item.setListPrice(new BigDecimal("100.00"));
        item.setDiscountRate(new BigDecimal("0.950"));
        item.setUnitPrice(new BigDecimal("95.00"));
        item.setSubtotal(new BigDecimal("190.00"));
        item.setSort(1);
        return item;
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(9L);
        customer.setName("某支队");
        return customer;
    }

    private BizOrder order(Long id, Long createdBy, String status) {
        BizOrder order = new BizOrder();
        order.setId(id);
        order.setOrderNo("O20261204000001");
        order.setQuotationId(20L);
        order.setCustomerId(9L);
        order.setCreatedBy(createdBy);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("113.00"));
        order.setCreatedAt(LocalDateTime.now().minusHours(2));
        order.setUpdatedAt(LocalDateTime.now());
        return order;
    }
}
