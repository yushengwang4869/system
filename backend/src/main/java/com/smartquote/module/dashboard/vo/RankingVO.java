package com.smartquote.module.dashboard.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 销售成交排行。
 */
@Getter
@Setter
public class RankingVO {

    private Long ownerId;
    private String ownerName;
    private BigDecimal dealAmount;
    private Long orderCount;
}
