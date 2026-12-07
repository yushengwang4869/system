package com.smartquote.module.order.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 订单详情。
 */
@Getter
@Setter
public class OrderDetailVO extends OrderListItemVO {

    private Long quotationVersionId;
    private List<OrderItemVO> items;
    private List<OrderStatusTimelineVO> statusTimeline;
    private String remark;
}
