package com.smartquote.module.quotation.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.quotation.entity.QuotationItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuotationPricingServiceTest {

    private final QuotationPricingService pricingService = new QuotationPricingService();

    @Test
    void shouldRoundLineSubtotalBeforeMultiplyingQty() {
        QuotationPricingService.ItemAmount amount =
                pricingService.calculateItem(new BigDecimal("33.33"), 3, new BigDecimal("0.950"));

        assertThat(amount.unitPrice()).isEqualByComparingTo("31.66");
        assertThat(amount.subtotal()).isEqualByComparingTo("94.99");
    }

    @Test
    void shouldRoundLineSubtotalHalfUp() {
        QuotationPricingService.ItemAmount amount =
                pricingService.calculateItem(new BigDecimal("10.01"), 5, new BigDecimal("0.701"));

        assertThat(amount.unitPrice()).isEqualByComparingTo("7.02");
        assertThat(amount.subtotal()).isEqualByComparingTo("35.09");
    }

    @Test
    void shouldRoundExactHalfCentUp() {
        QuotationPricingService.ItemAmount amount =
                pricingService.calculateItem(new BigDecimal("1.01"), 5, new BigDecimal("0.700"));

        assertThat(amount.subtotal()).isEqualByComparingTo("3.54");
    }

    @Test
    void shouldKeepListAmountWithFullDiscount() {
        QuotationPricingService.ItemAmount amount =
                pricingService.calculateItem(new BigDecimal("148500.00"), 1, BigDecimal.ONE);

        assertThat(amount.unitPrice()).isEqualByComparingTo("148500.00");
        assertThat(amount.subtotal()).isEqualByComparingTo("148500.00");
    }

    @Test
    void shouldApplyOrderDiscountAfterSummingAndRoundHalfUp() {
        QuotationPricingService.Totals totals = pricingService.calculateTotals(
                List.of(item("100.01"), item("0.02")), new BigDecimal("0.950"), BigDecimal.ZERO);

        assertThat(totals.totalAmount()).isEqualByComparingTo("95.03");
        assertThat(totals.finalAmount()).isEqualByComparingTo("95.03");
    }

    @Test
    void shouldRoundTaxAmountHalfUp() {
        QuotationPricingService.Totals totals = pricingService.calculateTotals(
                List.of(item("427.50")), BigDecimal.ONE, new BigDecimal("0.130"));

        assertThat(totals.totalAmount()).isEqualByComparingTo("427.50");
        assertThat(totals.finalAmount()).isEqualByComparingTo("483.08");
    }

    @Test
    void shouldCombineOrderDiscountAndTax() {
        QuotationPricingService.Totals totals = pricingService.calculateTotals(
                List.of(item("100.00")), new BigDecimal("0.950"), new BigDecimal("0.130"));

        assertThat(totals.totalAmount()).isEqualByComparingTo("95.00");
        assertThat(totals.finalAmount()).isEqualByComparingTo("107.35");
    }

    @Test
    void shouldReturnZeroTotalsForEmptyItems() {
        QuotationPricingService.Totals totals =
                pricingService.calculateTotals(List.of(), new BigDecimal("0.800"), new BigDecimal("0.300"));

        assertThat(totals.totalAmount()).isEqualByComparingTo("0.00");
        assertThat(totals.finalAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void shouldTreatNullRatesAsDefaults() {
        QuotationPricingService.Totals totals =
                pricingService.calculateTotals(List.of(item("100.00")), null, null);

        assertThat(totals.totalAmount()).isEqualByComparingTo("100.00");
        assertThat(totals.finalAmount()).isEqualByComparingTo("100.00");
    }

    @Test
    void shouldIgnoreNullSubtotalWhenSumming() {
        QuotationItem withoutSubtotal = new QuotationItem();
        QuotationPricingService.Totals totals =
                pricingService.calculateTotals(List.of(withoutSubtotal, item("10.00")), BigDecimal.ONE, null);

        assertThat(totals.totalAmount()).isEqualByComparingTo("10.00");
    }

    @Test
    void shouldAcceptDiscountBoundaries() {
        pricingService.validateDiscount(new BigDecimal("0.700"), "行折扣");
        pricingService.validateDiscount(new BigDecimal("1.000"), "行折扣");
    }

    @Test
    void shouldRejectDiscountBelowMinimum() {
        assertThatThrownBy(() -> pricingService.validateDiscount(new BigDecimal("0.699"), "行折扣"))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).contains("0.700–1.000");
                });
    }

    @Test
    void shouldRejectDiscountAboveMaximum() {
        assertThatThrownBy(() -> pricingService.validateDiscount(new BigDecimal("1.001"), "整单折扣"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldAcceptTaxBoundaries() {
        pricingService.validateTaxRate(BigDecimal.ZERO);
        pricingService.validateTaxRate(new BigDecimal("0.300"));
    }

    @Test
    void shouldRejectTaxAboveSpecMaximum() {
        assertThatThrownBy(() -> pricingService.validateTaxRate(new BigDecimal("0.301")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID);
                    assertThat(ex.getMessage()).isEqualTo("税率需在 0.000–0.300 之间");
                });
    }

    @Test
    void shouldRejectNegativeTaxRate() {
        assertThatThrownBy(() -> pricingService.validateTaxRate(new BigDecimal("-0.001")))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldRejectNonPositiveQty() {
        assertThatThrownBy(() -> pricingService.calculateItem(new BigDecimal("10.00"), 0, BigDecimal.ONE))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("数量必须大于 0"));
        assertThatThrownBy(() -> pricingService.calculateItem(new BigDecimal("10.00"), -1, BigDecimal.ONE))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("数量必须大于 0"));
    }

    @Test
    void shouldRejectNullListPrice() {
        assertThatThrownBy(() -> pricingService.calculateItem(null, 1, BigDecimal.ONE))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("商品价格不能为空"));
    }

    private QuotationItem item(String subtotal) {
        QuotationItem item = new QuotationItem();
        item.setSubtotal(new BigDecimal(subtotal));
        return item;
    }
}
