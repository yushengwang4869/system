package com.smartquote.module.customer.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 客户 360 聚合视图。
 */
@Getter
@Setter
public class Customer360VO {

    private CustomerVO customer;
    private List<CustomerQuotationVO> quotations;
    private List<CustomerOrderVO> orders;
    private List<FollowUpVO> followUps;
    private List<OpportunityVO> opportunities;
    private BigDecimal dealAmount;
}
