package com.smartquote.module.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 新增/编辑商品请求；阶梯价字段由 T21 补充。
 */
@Getter
@Setter
public class ProductSaveReq {

    @NotBlank(message = "商品编码不能为空")
    @Size(max = 64, message = "商品编码长度不能超过 64")
    private String code;

    @NotNull(message = "商品分类不能为空")
    private Long categoryId;

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 128, message = "商品名称长度不能超过 128")
    private String name;

    @Size(max = 16, message = "单位长度不能超过 16")
    private String unit;

    @NotNull(message = "基础价不能为空")
    @DecimalMin(value = "0.00", message = "基础价不能小于 0")
    @Digits(integer = 10, fraction = 2, message = "基础价最多 10 位整数和 2 位小数")
    private BigDecimal basePrice;

    @DecimalMin(value = "0.00", message = "成本价不能小于 0")
    @Digits(integer = 10, fraction = 2, message = "成本价最多 10 位整数和 2 位小数")
    private BigDecimal costPrice;

    private Map<String, Object> params;

    @Size(max = 255, message = "卖点标签长度不能超过 255")
    private String tags;

    private String description;

    @Size(max = 512, message = "主图 URL 长度不能超过 512")
    private String imageUrl;

    @Min(value = 1, message = "最小购买量必须大于 0")
    private Integer minQty;

    @Min(value = 1, message = "最大购买量必须大于 0")
    private Integer maxQty;

    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;

    /**
     * 阶梯价列表；null 表示不修改现有阶梯价，空列表表示清空。
     */
    @Valid
    private List<PriceTierReq> priceTiers;
}
