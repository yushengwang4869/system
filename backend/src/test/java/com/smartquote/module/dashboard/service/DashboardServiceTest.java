package com.smartquote.module.dashboard.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.dashboard.mapper.DashboardMapper;
import com.smartquote.module.dashboard.vo.CategoryHeatVO;
import com.smartquote.module.dashboard.vo.MonthlyAmountVO;
import com.smartquote.module.dashboard.vo.MySummaryVO;
import com.smartquote.module.dashboard.vo.OverviewVO;
import com.smartquote.module.dashboard.vo.RankingVO;
import com.smartquote.module.dashboard.vo.RecentQuotationVO;
import com.smartquote.module.dashboard.vo.TrendVO;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private DashboardMapper dashboardMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private ObjectMapper objectMapper;
    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        dashboardService = new DashboardService(dashboardMapper, stringRedisTemplate, objectMapper,
                new DashboardAnchor(""));
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldCalculateOverviewMetricsAndWriteCache() {
        when(dashboardMapper.sumQuotationAmount(any(), any())).thenReturn(new BigDecimal("100000.00"));
        when(dashboardMapper.sumCompletedOrderAmount(any(), any())).thenReturn(new BigDecimal("25000.00"));
        when(dashboardMapper.countQuotations(any(), any())).thenReturn(10L);
        when(dashboardMapper.countCompletedOrders(any(), any())).thenReturn(2L);
        when(dashboardMapper.countCompletedCustomers(any(), any())).thenReturn(2L);
        when(dashboardMapper.avgApprovalHours(any(), any())).thenReturn(new BigDecimal("1.2345"));
        when(dashboardMapper.countAiConversations(any(), any())).thenReturn(4L);
        when(dashboardMapper.countAiAdoptedQuotations(any(), any())).thenReturn(1L);

        OverviewVO overview = dashboardService.overview(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(overview.getQuoteAmount()).isEqualByComparingTo("100000.00");
        assertThat(overview.getDealAmount()).isEqualByComparingTo("25000.00");
        assertThat(overview.getConversionRate()).isEqualByComparingTo("0.2000");
        assertThat(overview.getAvgCustomerValue()).isEqualByComparingTo("12500.00");
        assertThat(overview.getAvgApprovalHours()).isEqualByComparingTo("1.23");
        assertThat(overview.getAiAdoptionRate()).isEqualByComparingTo("0.2500");
        verify(valueOperations).set(eq("dashboard:overview:2026-11-01_2026-11-30"),
                anyString(), eq(Duration.ofMinutes(5)));
    }

    @Test
    void shouldReturnZeroWhenNoData() {
        when(dashboardMapper.sumQuotationAmount(any(), any())).thenReturn(null);
        when(dashboardMapper.sumCompletedOrderAmount(any(), any())).thenReturn(null);
        when(dashboardMapper.countQuotations(any(), any())).thenReturn(0L);
        when(dashboardMapper.countCompletedOrders(any(), any())).thenReturn(0L);
        when(dashboardMapper.countCompletedCustomers(any(), any())).thenReturn(0L);

        OverviewVO overview = dashboardService.overview(null, null);

        assertThat(overview.getQuoteAmount()).isEqualByComparingTo("0.00");
        assertThat(overview.getDealAmount()).isEqualByComparingTo("0.00");
        assertThat(overview.getConversionRate()).isEqualByComparingTo("0.0000");
        assertThat(overview.getAvgCustomerValue()).isEqualByComparingTo("0.00");
        assertThat(overview.getAvgApprovalHours()).isEqualByComparingTo("0.00");
        assertThat(overview.getAiAdoptionRate()).isEqualByComparingTo("0.0000");
    }

    @Test
    void shouldServeFromCacheWithoutQueryingDatabase() throws Exception {
        OverviewVO cached = new OverviewVO();
        cached.setQuoteAmount(new BigDecimal("88.00"));
        when(valueOperations.get("dashboard:overview:2026-11-01_2026-11-30"))
                .thenReturn(objectMapper.writeValueAsString(cached));

        OverviewVO overview = dashboardService.overview(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(overview.getQuoteAmount()).isEqualByComparingTo("88.00");
        verifyNoInteractions(dashboardMapper);
    }

    @Test
    void shouldFallbackToQueryWhenCacheContentBroken() {
        when(valueOperations.get(anyString())).thenReturn("{not-json");
        when(dashboardMapper.sumQuotationAmount(any(), any())).thenReturn(new BigDecimal("10.00"));
        when(dashboardMapper.sumCompletedOrderAmount(any(), any())).thenReturn(BigDecimal.ZERO);
        when(dashboardMapper.countQuotations(any(), any())).thenReturn(1L);

        OverviewVO overview = dashboardService.overview(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(overview.getQuoteAmount()).isEqualByComparingTo("10.00");
    }

    @Test
    void shouldUseConfiguredAnchorDateForDefaultRange() {
        DashboardService anchored = new DashboardService(dashboardMapper, stringRedisTemplate, objectMapper,
                new DashboardAnchor("2026-12-07"));

        anchored.overview(null, null);

        verify(valueOperations).set(eq("dashboard:overview:2026-11-08_2026-12-07"),
                anyString(), eq(Duration.ofMinutes(5)));
    }

    @Test
    void shouldRejectReversedDateRange() {
        assertThatThrownBy(() -> dashboardService.overview(
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(BizException.class)
                .satisfies(exception -> assertThat(((BizException) exception).getErrorCode())
                        .isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldBuildTrendWithZeroFilledMonths() {
        YearMonth end = YearMonth.now();
        String current = end.toString();
        String previous = end.minusMonths(1).toString();

        MonthlyAmountVO quoteRow = new MonthlyAmountVO();
        quoteRow.setMonth(current);
        quoteRow.setAmount(new BigDecimal("500.00"));
        MonthlyAmountVO dealRow = new MonthlyAmountVO();
        dealRow.setMonth(previous);
        dealRow.setAmount(new BigDecimal("200.00"));
        when(dashboardMapper.selectMonthlyQuotationAmount(any(), any())).thenReturn(List.of(quoteRow));
        when(dashboardMapper.selectMonthlyDealAmount(any(), any())).thenReturn(List.of(dealRow));

        TrendVO trend = dashboardService.trend(3);

        assertThat(trend.getMonths()).containsExactly(
                end.minusMonths(2).toString(), previous, current);
        assertThat(trend.getQuoteAmounts()).containsExactly(
                new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("500.00"));
        assertThat(trend.getDealAmounts()).containsExactly(
                new BigDecimal("0.00"), new BigDecimal("200.00"), new BigDecimal("0.00"));
    }

    @Test
    void shouldNormalizeTrendMonthsToValidRange() {
        when(dashboardMapper.selectMonthlyQuotationAmount(any(), any())).thenReturn(List.of());
        when(dashboardMapper.selectMonthlyDealAmount(any(), any())).thenReturn(List.of());

        dashboardService.trend(0);
        dashboardService.trend(100);

        verify(valueOperations).set(eq("dashboard:trend:1"), anyString(), eq(Duration.ofMinutes(5)));
        verify(valueOperations).set(eq("dashboard:trend:24"), anyString(), eq(Duration.ofMinutes(5)));
    }

    @Test
    void shouldCalculateCategoryHeatRatios() {
        CategoryHeatVO first = category(1L, "软件系统", "75.00");
        CategoryHeatVO second = category(2L, "配套服务", "25.00");
        when(dashboardMapper.selectCategoryHeat(any(), any())).thenReturn(List.of(first, second));

        List<CategoryHeatVO> rows = dashboardService.categoryHeat(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getRatio()).isEqualByComparingTo("0.7500");
        assertThat(rows.get(1).getRatio()).isEqualByComparingTo("0.2500");
    }

    @Test
    void shouldLimitRankingRange() {
        RankingVO ranking = new RankingVO();
        ranking.setOwnerId(5L);
        ranking.setOwnerName("销售");
        ranking.setDealAmount(new BigDecimal("100.005"));
        ranking.setOrderCount(null);
        when(dashboardMapper.selectRanking(50)).thenReturn(List.of(ranking));

        List<RankingVO> rows = dashboardService.ranking(100);

        assertThat(rows.get(0).getDealAmount()).isEqualByComparingTo("100.01");
        assertThat(rows.get(0).getOrderCount()).isZero();
        verify(dashboardMapper).selectRanking(50);
    }

    @Test
    void shouldBuildMySummaryForCurrentUser() {
        UserContext.set(new JwtUtil.JwtPayload(9L, "sales", "SALES", "jti",
                Instant.now().plusSeconds(60)));
        RecentQuotationVO recent = new RecentQuotationVO();
        recent.setId(1L);
        when(dashboardMapper.countMyQuotations(9L)).thenReturn(6L);
        when(dashboardMapper.countPendingApprovals(9L)).thenReturn(2L);
        when(dashboardMapper.sumMyMonthDealAmount(eq(9L), any(), any()))
                .thenReturn(new BigDecimal("3000.00"));
        when(dashboardMapper.selectRecentQuotations(9L)).thenReturn(List.of(recent));

        MySummaryVO summary = dashboardService.mySummary();

        assertThat(summary.getMyQuotationCount()).isEqualTo(6L);
        assertThat(summary.getPendingApprovalCount()).isEqualTo(2L);
        assertThat(summary.getMonthDealAmount()).isEqualByComparingTo("3000.00");
        assertThat(summary.getRecentQuotations()).hasSize(1);
    }

    private CategoryHeatVO category(Long id, String name, String amount) {
        CategoryHeatVO vo = new CategoryHeatVO();
        vo.setCategoryId(id);
        vo.setCategoryName(name);
        vo.setAmount(new BigDecimal(amount));
        return vo;
    }
}
