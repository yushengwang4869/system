package com.smartquote.module.quotation.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.quotation.entity.QuotationItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * 报价算价引擎：行金额、整单未税金额与含税总价统一在此计算。
 *
 * <p>金额口径以 {@code schema.md} 为准：
 * 行小计 = round(listPrice × qty × 行折扣, 2)，
 * 未税金额 = round(Σ行小计 × 整单折扣, 2)，
 * 含税总价 = round(未税金额 × (1 + 税率), 2)，均使用 HALF_UP。</p>
 */
@Component
public class QuotationPricingService {

    public static final BigDecimal MIN_DISCOUNT = new BigDecimal("0.700");
    public static final BigDecimal MAX_DISCOUNT = new BigDecimal("1.000");
    public static final BigDecimal MAX_TAX_RATE = new BigDecimal("0.300");

    private static final BigDecimal ONE = new BigDecimal("1.000");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int SCALE = 2;

    /**
     * 计算单行折后单价与小计。折后单价仅用于展示，小计按契约先乘数量再舍入。
     */
    public ItemAmount calculateItem(BigDecimal listPrice, int qty, BigDecimal discountRate) {
        if (listPrice == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "商品价格不能为空");
        }
        if (qty < 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "数量必须大于 0");
        }
        BigDecimal discount = discountRate == null ? ONE : discountRate;
        validateDiscount(discount, "行折扣");

        BigDecimal unitPrice = listPrice.multiply(discount).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal subtotal = listPrice.multiply(BigDecimal.valueOf(qty)).multiply(discount)
                .setScale(SCALE, RoundingMode.HALF_UP);
        return new ItemAmount(unitPrice, subtotal);
    }

    /**
     * 汇总整单金额。空明细按 0 处理，空折扣/税率分别按 1.000/0.000 处理。
     */
    public Totals calculateTotals(List<QuotationItem> items, BigDecimal orderDiscount, BigDecimal taxRate) {
        BigDecimal discount = orderDiscount == null ? ONE : orderDiscount;
        BigDecimal tax = taxRate == null ? ZERO : taxRate;
        validateDiscount(discount, "整单折扣");
        validateTaxRate(tax);

        BigDecimal sum = items == null ? ZERO : items.stream()
                .map(QuotationItem::getSubtotal)
                .filter(Objects::nonNull)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal totalAmount = sum.multiply(discount).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal finalAmount = totalAmount.multiply(BigDecimal.ONE.add(tax))
                .setScale(SCALE, RoundingMode.HALF_UP);
        return new Totals(totalAmount, finalAmount);
    }

    public void validateDiscount(BigDecimal discount, String label) {
        if (discount == null || discount.compareTo(MIN_DISCOUNT) < 0 || discount.compareTo(MAX_DISCOUNT) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, label + "需在 0.700–1.000 之间");
        }
    }

    public void validateTaxRate(BigDecimal taxRate) {
        if (taxRate == null || taxRate.compareTo(ZERO) < 0 || taxRate.compareTo(MAX_TAX_RATE) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "税率需在 0.000–0.300 之间");
        }
    }

    public record ItemAmount(BigDecimal unitPrice, BigDecimal subtotal) {
    }

    public record Totals(BigDecimal totalAmount, BigDecimal finalAmount) {
    }
}
