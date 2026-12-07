package com.smartquote.module.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.mapper.CustomerMapper;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.order.entity.BizOrder;
import com.smartquote.module.order.entity.BizOrderItem;
import com.smartquote.module.order.mapper.BizOrderItemMapper;
import com.smartquote.module.order.mapper.BizOrderMapper;
import com.smartquote.module.order.vo.OrderDetailVO;
import com.smartquote.module.order.vo.OrderItemVO;
import com.smartquote.module.order.vo.OrderListItemVO;
import com.smartquote.module.order.vo.OrderStatusTimelineVO;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.entity.QuotationItem;
import com.smartquote.module.quotation.entity.QuotationVersion;
import com.smartquote.module.quotation.mapper.QuotationItemMapper;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import com.smartquote.module.quotation.service.QuotationVersionService;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 订单转单、查询、状态机流转与导出数据组装。
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final long MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter ORDER_NO_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Set<String> OWN_ONLY_ROLES = Set.of("SALES", "CUSTOMER");
    private static final Set<String> ALL_STATUSES = Set.of("PENDING", "CONFIRMED", "SHIPPED", "COMPLETED", "CANCELLED");
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "PENDING", Set.of("CONFIRMED", "CANCELLED"),
            "CONFIRMED", Set.of("SHIPPED", "CANCELLED"),
            "SHIPPED", Set.of("COMPLETED"),
            "COMPLETED", Set.of(),
            "CANCELLED", Set.of());

    private final BizOrderMapper orderMapper;
    private final BizOrderItemMapper orderItemMapper;
    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper quotationItemMapper;
    private final CustomerMapper customerMapper;
    private final QuotationVersionService versionService;
    private final NotificationService notificationService;

    /**
     * 报价转订单：仅 APPROVED 可转，同一报价仅允许一个未取消订单，金额与明细取 ORDER 快照。
     */
    @Transactional
    public OrderDetailVO convert(Long quotationId, String remark) {
        Quotation quotation = quotationMapper.selectById(quotationId);
        if (quotation == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "报价不存在: " + quotationId);
        }
        if (ownOnly() && !quotation.getOwnerId().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权操作该报价: " + quotation.getQuoteNo());
        }
        if (!"APPROVED".equals(quotation.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "仅审批通过的报价可以转订单");
        }
        Long activeOrders = orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getQuotationId, quotationId)
                .ne(BizOrder::getStatus, "CANCELLED"));
        if (activeOrders != null && activeOrders > 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该报价已存在未取消订单");
        }

        LocalDateTime now = LocalDateTime.now();
        List<QuotationItem> items = quotationItemMapper.selectList(Wrappers.<QuotationItem>lambdaQuery()
                .eq(QuotationItem::getQuotationId, quotationId)
                .orderByAsc(QuotationItem::getSort)
                .orderByAsc(QuotationItem::getId));
        Customer customer = customerMapper.selectById(quotation.getCustomerId());

        VersionVO version = versionService.snapshot(quotation, items, customer, "ORDER", "转订单");
        quotation.setStatus("CONVERTED");
        quotation.setUpdatedAt(now);
        quotationMapper.updateById(quotation);

        QuotationVersion orderVersion = versionService.requireVersion(quotationId, version.getVersionNo());
        QuotationVersionService.RollbackContent content = versionService.parseRollback(orderVersion);

        BizOrder order = new BizOrder();
        order.setQuotationId(quotationId);
        order.setQuotationVersionId(orderVersion.getId());
        order.setCustomerId(content.customerId());
        order.setTotalAmount(content.finalAmount());
        order.setStatus("PENDING");
        order.setRemark(StringUtils.hasText(remark) ? remark.trim() : null);
        order.setCreatedBy(currentUserId());
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        insertOrder(order);

        for (QuotationItem item : content.items()) {
            BizOrderItem orderItem = new BizOrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setProductId(item.getProductId());
            orderItem.setProductName(item.getProductName());
            orderItem.setUnit(item.getUnit());
            orderItem.setQty(item.getQty());
            orderItem.setUnitPrice(item.getUnitPrice());
            orderItem.setSubtotal(item.getSubtotal());
            orderItem.setCreatedAt(now);
            orderItemMapper.insert(orderItem);
        }

        Long notifyUser = quotation.getOwnerId() == null ? currentUserId() : quotation.getOwnerId();
        notificationService.create(notifyUser, "报价已转订单",
                "报价 " + quotation.getQuoteNo() + " 已生成订单 " + order.getOrderNo() + "。",
                "SYSTEM", "ORDER", order.getId());
        return detail(order.getId());
    }

    public PageResult<OrderListItemVO> page(String status, Long customerId, LocalDate start, LocalDate end,
                                            long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDateTime startTime = start == null ? null : start.atStartOfDay();
        LocalDateTime endTime = end == null ? null : end.plusDays(1).atStartOfDay();
        Page<OrderListItemVO> pageRequest = new Page<>(safePage, safeSize);
        orderMapper.selectPageVO(pageRequest, ownOnly() ? currentUserId() : null,
                status, customerId, startTime, endTime);
        return new PageResult<>(pageRequest.getRecords(), pageRequest.getTotal(), safePage, safeSize);
    }

    public OrderDetailVO detail(Long id) {
        BizOrder order = requireAccessible(id);
        Quotation quotation = quotationMapper.selectById(order.getQuotationId());
        Customer customer = customerMapper.selectById(order.getCustomerId());

        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setCustomerName(customer == null ? null : customer.getName());
        vo.setQuoteNo(quotation == null ? null : quotation.getQuoteNo());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setCreatedAt(order.getCreatedAt());
        vo.setQuotationVersionId(order.getQuotationVersionId());
        vo.setRemark(order.getRemark());
        vo.setItems(listItems(order.getId()).stream().map(this::toItemVO).toList());
        vo.setStatusTimeline(buildTimeline(order));
        return vo;
    }

    /**
     * 状态机：PENDING→CONFIRMED/CANCELLED，CONFIRMED→SHIPPED/CANCELLED，SHIPPED→COMPLETED，终态不可变。
     */
    @Transactional
    public void updateStatus(Long id, String toStatus, String remark) {
        BizOrder order = requireAccessible(id);
        if (!StringUtils.hasText(toStatus)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标状态不能为空");
        }
        String target = toStatus.trim().toUpperCase();
        if (!ALL_STATUSES.contains(target)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "非法的订单状态: " + toStatus);
        }
        Set<String> allowed = TRANSITIONS.getOrDefault(order.getStatus(), Set.of());
        if (!allowed.contains(target)) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "订单状态不允许从 " + order.getStatus() + " 流转到 " + target);
        }
        LocalDateTime now = LocalDateTime.now();
        String newRemark = StringUtils.hasText(remark) ? remark.trim() : null;
        int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                .eq(BizOrder::getId, id)
                .eq(BizOrder::getStatus, order.getStatus())
                .set(BizOrder::getStatus, target)
                .set(BizOrder::getUpdatedAt, now)
                .set(newRemark != null, BizOrder::getRemark, newRemark));
        if (updated == 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "订单状态已变化，请刷新后重试");
        }
    }

    private BizOrder requireAccessible(Long id) {
        BizOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在: " + id);
        }
        if (ownOnly() && !order.getCreatedBy().equals(currentUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问该订单: " + order.getOrderNo());
        }
        return order;
    }

    private void insertOrder(BizOrder order) {
        String prefix = "O" + LocalDate.now().format(ORDER_NO_DATE);
        for (int attempt = 0; attempt < 5; attempt++) {
            String maxOrderNo = orderMapper.selectMaxOrderNo(prefix);
            int sequence = 1;
            if (maxOrderNo != null && maxOrderNo.length() > prefix.length()) {
                try {
                    sequence = Integer.parseInt(maxOrderNo.substring(prefix.length())) + 1;
                } catch (NumberFormatException ignored) {
                    sequence = 1;
                }
            }
            order.setId(null);
            order.setOrderNo(prefix + String.format("%06d", sequence));
            try {
                orderMapper.insert(order);
                return;
            } catch (DuplicateKeyException ex) {
                // 单号冲突时重试
            }
        }
        throw new BizException(ErrorCode.STATE_CONFLICT, "订单号生成失败，请重试");
    }

    private List<BizOrderItem> listItems(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<BizOrderItem>lambdaQuery()
                .eq(BizOrderItem::getOrderId, orderId)
                .orderByAsc(BizOrderItem::getId));
    }

    private OrderItemVO toItemVO(BizOrderItem item) {
        OrderItemVO vo = new OrderItemVO();
        vo.setId(item.getId());
        vo.setProductId(item.getProductId());
        vo.setProductName(item.getProductName());
        vo.setUnit(item.getUnit());
        vo.setQty(item.getQty());
        vo.setUnitPrice(item.getUnitPrice());
        vo.setSubtotal(item.getSubtotal());
        return vo;
    }

    private List<OrderStatusTimelineVO> buildTimeline(BizOrder order) {
        List<String> path = switch (order.getStatus()) {
            case "CONFIRMED" -> List.of("PENDING", "CONFIRMED");
            case "SHIPPED" -> List.of("PENDING", "CONFIRMED", "SHIPPED");
            case "COMPLETED" -> List.of("PENDING", "CONFIRMED", "SHIPPED", "COMPLETED");
            case "CANCELLED" -> List.of("PENDING", "CANCELLED");
            default -> List.of("PENDING");
        };
        List<OrderStatusTimelineVO> timeline = new ArrayList<>(path.size());
        for (String status : path) {
            LocalDateTime time = null;
            if ("PENDING".equals(status)) {
                time = order.getCreatedAt();
            } else if (status.equals(order.getStatus())) {
                time = order.getUpdatedAt();
            }
            timeline.add(new OrderStatusTimelineVO(status, time));
        }
        return timeline;
    }

    private boolean ownOnly() {
        return OWN_ONLY_ROLES.contains(UserContext.currentRole());
    }

    private Long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}
