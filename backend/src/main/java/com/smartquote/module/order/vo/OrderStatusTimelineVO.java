package com.smartquote.module.order.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 订单状态时间线节点。
 */
@Getter
@Setter
public class OrderStatusTimelineVO {

    private String status;
    private LocalDateTime time;

    public OrderStatusTimelineVO() {
    }

    public OrderStatusTimelineVO(String status, LocalDateTime time) {
        this.status = status;
        this.time = time;
    }
}
