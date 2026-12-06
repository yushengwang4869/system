package com.smartquote.module.quotation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新增/编辑报价请求。
 */
@Getter
@Setter
public class QuotationSaveReq {

    @NotBlank(message = "方案名称不能为空")
    @Size(max = 64, message = "方案名称长度不能超过 64")
    private String title;

    @NotNull(message = "客户不能为空")
    private Long customerId;

    private Long opportunityId;

    @DecimalMin(value = "0.000", message = "税率不能小于 0")
    @DecimalMax(value = "0.300", message = "税率不能大于 0.300")
    @Digits(integer = 1, fraction = 3, message = "税率最多 3 位小数")
    private BigDecimal taxRate;

    @DecimalMin(value = "0.700", message = "整单折扣不能低于 0.700")
    @DecimalMax(value = "1.000", message = "整单折扣不能高于 1.000")
    @Digits(integer = 1, fraction = 3, message = "整单折扣最多 3 位小数")
    private BigDecimal discountRate;

    private LocalDate validUntil;

    @Size(max = 512, message = "备注长度不能超过 512")
    private String remark;

    private String expectedUpdatedAt;

    @Valid
    private List<QuotationItemSaveReq> items;
}
