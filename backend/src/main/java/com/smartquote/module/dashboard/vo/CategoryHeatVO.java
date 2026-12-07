package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 品类报价金额与占比。
 */
@Getter
@Setter
public class CategoryHeatVO {

    private Long categoryId;
    private String categoryName;
    private BigDecimal amount;
    private BigDecimal ratio;
}
