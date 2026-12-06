package com.smartquote.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品阶梯价表 product_price_tier。
 */
@Getter
@Setter
@TableName("product_price_tier")
public class ProductPriceTier {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private Integer minQty;
    private Integer maxQty;
    private BigDecimal price;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
