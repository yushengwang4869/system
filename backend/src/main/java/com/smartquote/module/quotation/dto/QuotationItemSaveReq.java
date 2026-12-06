package com.smartquote.module.quotation.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 报价明细新增/编辑请求。
 */
@Getter
@Setter
public class QuotationItemSaveReq {

    @NotNull(message = "商品不能为空")
    private Long productId;

    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量必须大于 0")
    private Integer qty;

    @DecimalMin(value = "0.700", message = "行折扣不能低于 0.700")
    @DecimalMax(value = "1.000", message = "行折扣不能高于 1.000")
    @Digits(integer = 1, fraction = 3, message = "行折扣最多 3 位小数")
    private BigDecimal discountRate;
}
