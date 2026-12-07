package com.smartquote.module.approval.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 折扣策略 discount_policy。
 */
@Getter
@Setter
@TableName("discount_policy")
public class DiscountPolicy {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String roleCode;
    private BigDecimal selfApproveRate;
    private String firstApproverRole;
    private BigDecimal secondThresholdRate;
    private String secondApproverRole;
    private Integer status;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}
