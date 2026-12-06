package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 商品列表视图。
 */
@Getter
@Setter
public class ProductVO {

    private Long id;
    private String code;
    private String name;
    private Long categoryId;
    private String categoryName;
    private String unit;
    private BigDecimal basePrice;
    private String tags;
    private String imageUrl;
    private Integer minQty;
    private Integer maxQty;
    private Integer status;
}
