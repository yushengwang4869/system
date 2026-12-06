package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商机视图。
 */
@Getter
@Setter
public class OpportunityVO {

    private Long id;
    private Long customerId;
    private String name;
    private String stage;
    private BigDecimal estimatedAmount;
    private LocalDate expectedDate;
    private Long ownerId;
    private LocalDateTime createdAt;
}
