package com.smartquote.module.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 阶梯价区间：minQty <= qty <= maxQty 命中 price，maxQty 为空表示不限上限。
 */
@Getter
@Setter
public class PriceTierReq {

    @NotNull(message = "阶梯价起始数量不能为空")
    @Min(value = 1, message = "阶梯价起始数量必须大于 0")
    private Integer minQty;

    @Min(value = 1, message = "阶梯价结束数量必须大于 0")
    private Integer maxQty;

    @NotNull(message = "阶梯价不能为空")
    @DecimalMin(value = "0.00", message = "阶梯价不能小于 0")
    @Digits(integer = 10, fraction = 2, message = "阶梯价最多 10 位整数和 2 位小数")
    private BigDecimal price;
}
