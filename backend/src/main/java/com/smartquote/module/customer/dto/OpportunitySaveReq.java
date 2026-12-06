package com.smartquote.module.customer.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新增/编辑商机请求。
 */
@Getter
@Setter
public class OpportunitySaveReq {

    @NotNull(message = "客户不能为空")
    private Long customerId;

    @NotBlank(message = "商机名称不能为空")
    @Size(max = 128, message = "商机名称长度不能超过 128")
    private String name;

    @Pattern(regexp = "^(INITIAL|NEED_CONFIRMED|QUOTING|WON|LOST)$",
            message = "商机阶段只能是 INITIAL/NEED_CONFIRMED/QUOTING/WON/LOST")
    private String stage;

    @DecimalMin(value = "0.00", message = "预计金额不能小于 0")
    @Digits(integer = 10, fraction = 2, message = "预计金额最多 10 位整数和 2 位小数")
    private BigDecimal estimatedAmount;

    private LocalDate expectedDate;

    @Size(max = 512, message = "备注长度不能超过 512")
    private String remark;
}
