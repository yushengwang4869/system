package com.smartquote.module.quotation.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 多方案对比视图：报价并排字段 + 按商品对齐的明细单元格与差异标记。
 */
@Getter
@Setter
public class QuotationCompareVO {

    private List<CompareQuotationVO> quotations;
    private List<CompareItemVO> items;

    @Getter
    @Setter
    public static class CompareQuotationVO {
        private Long id;
        private String quoteNo;
        private String title;
        private String status;
        private BigDecimal discountRate;
        private BigDecimal taxRate;
        private BigDecimal totalAmount;
        private BigDecimal finalAmount;
        private Integer itemCount;
        private LocalDate validUntil;
    }

    @Getter
    @Setter
    public static class CompareItemVO {
        private Long productId;
        private String productName;
        private String unit;
        /** 存在性、数量或价格任一不同即为 true，供前端高亮与“只看差异”过滤。 */
        private Boolean different;
        /** 与 quotations 顺序一一对应。 */
        private List<ItemCellVO> cells;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemCellVO {
        private Long quotationId;
        private Boolean present;
        private Integer qty;
        private BigDecimal listPrice;
        private BigDecimal discountRate;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;
    }
}
