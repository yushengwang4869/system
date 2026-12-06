package com.smartquote.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品表 product。
 */
@Getter
@Setter
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private Long categoryId;
    private String name;
    private String unit;
    private BigDecimal basePrice;
    private BigDecimal costPrice;
    private String params;
    private String tags;
    private String description;
    private String imageUrl;
    private Integer minQty;
    private Integer maxQty;
    private Integer status;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deleted;
}
