package com.smartquote.module.approval.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 折扣策略保存请求。
 */
@Getter
@Setter
public class DiscountPolicySaveReq {

    private String roleCode;
    private BigDecimal selfApproveRate;
    private String firstApproverRole;
    private BigDecimal secondThresholdRate;
    private String secondApproverRole;
    private Integer status;
}
