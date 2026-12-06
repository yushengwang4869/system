package com.smartquote.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品价格变更历史表 product_price_history。
 */
@Getter
@Setter
@TableName("product_price_history")
public class ProductPriceHistory {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long productId;
    private BigDecimal oldPrice;
    private BigDecimal newPrice;
    private Long operatorId;
    private String reason;
    private LocalDateTime createdAt;
}
