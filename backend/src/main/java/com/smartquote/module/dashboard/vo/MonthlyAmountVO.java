package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 月度金额聚合结果，仅供趋势接口内部拼装使用。
 */
@Getter
@Setter
public class MonthlyAmountVO {

    private String month;
    private BigDecimal amount;
}
