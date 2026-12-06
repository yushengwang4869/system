package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 阶梯价视图。
 */
@Getter
@Setter
public class PriceTierVO {

    private Integer minQty;
    private Integer maxQty;
    private BigDecimal price;
}
