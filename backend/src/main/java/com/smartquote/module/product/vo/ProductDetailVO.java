package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 商品详情视图。
 */
@Getter
@Setter
public class ProductDetailVO extends ProductVO {

    private BigDecimal costPrice;
    private Map<String, Object> params;
    private String description;
    private Integer version;
    private List<PriceTierVO> priceTiers;
}
