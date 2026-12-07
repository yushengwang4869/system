package com.smartquote.module.approval.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 折扣策略视图。
 */
@Getter
@Setter
public class DiscountPolicyVO {

    private Long id;
    private String roleCode;
    private BigDecimal selfApproveRate;
    private String firstApproverRole;
    private BigDecimal secondThresholdRate;
    private String secondApproverRole;
    private Integer status;
    private LocalDateTime updatedAt;
}
