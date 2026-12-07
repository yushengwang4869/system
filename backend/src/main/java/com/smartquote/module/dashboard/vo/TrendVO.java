package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 近 N 个月报价额与成交额趋势。
 */
@Getter
@Setter
public class TrendVO {

    private List<String> months;
    private List<BigDecimal> quoteAmounts;
    private List<BigDecimal> dealAmounts;
}
