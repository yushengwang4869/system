package com.smartquote.module.quotation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 报价单 quotation。
 */
@Getter
@Setter
@TableName("quotation")
public class Quotation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String quoteNo;
    private String title;
    private Long customerId;
    private Long opportunityId;
    private String status;
    private BigDecimal discountRate;
    private BigDecimal taxRate;
    private BigDecimal totalAmount;
    private BigDecimal finalAmount;
    private LocalDate validUntil;
    private Integer currentVersion;
    private Long ownerId;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime lockedAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deleted;
}
