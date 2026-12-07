package com.smartquote.module.order.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 订单状态流转请求。
 */
@Getter
@Setter
public class OrderStatusReq {

    private String toStatus;
    private String remark;
}
