package com.smartquote.module.dashboard.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartquote.common.constant.CacheKeyConstants;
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
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 经营大屏与个人看板聚合服务，结果缓存 5 分钟。
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2);
    private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(4);
    private static final int DEFAULT_RANGE_DAYS = 30;
    private static final int DEFAULT_TREND_MONTHS = 12;
    private static final int MAX_TREND_MONTHS = 24;
    private static final int DEFAULT_RANKING_LIMIT = 10;
    private static final int MAX_RANKING_LIMIT = 50;
    private static final String UNCATEGORIZED = "未分类";

    private static final TypeReference<OverviewVO> OVERVIEW_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<TrendVO> TREND_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<MySummaryVO> MY_SUMMARY_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<CategoryHeatVO>> CATEGORY_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<RankingVO>> RANKING_TYPE = new TypeReference<>() {
    };

    private final DashboardMapper dashboardMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final DashboardAnchor dashboardAnchor;

    public OverviewVO overview(LocalDate start, LocalDate end) {
        DateRange range = resolveRange(start, end);
        return cached(CacheKeyConstants.DASHBOARD_OVERVIEW + range.cacheKey(), OVERVIEW_TYPE,
                () -> buildOverview(range));
    }

    public MySummaryVO mySummary() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return cached(CacheKeyConstants.DASHBOARD_MY_SUMMARY + userId, MY_SUMMARY_TYPE,
                () -> buildMySummary(userId));
    }

    public TrendVO trend(Integer months) {
        int safeMonths = months == null ? DEFAULT_TREND_MONTHS
                : Math.min(Math.max(months, 1), MAX_TREND_MONTHS);
        return cached(CacheKeyConstants.DASHBOARD_TREND + safeMonths, TREND_TYPE,
                () -> buildTrend(safeMonths));
    }

    public List<CategoryHeatVO> categoryHeat(LocalDate start, LocalDate end) {
        DateRange range = resolveRange(start, end);
        return cached(CacheKeyConstants.DASHBOARD_CATEGORY + range.cacheKey(), CATEGORY_TYPE,
                () -> buildCategoryHeat(range));
    }

    public List<RankingVO> ranking(Integer limit) {
        int safeLimit = limit == null ? DEFAULT_RANKING_LIMIT
                : Math.min(Math.max(limit, 1), MAX_RANKING_LIMIT);
        return cached(CacheKeyConstants.DASHBOARD_RANKING + safeLimit, RANKING_TYPE,
                () -> buildRanking(safeLimit));
    }

    private OverviewVO buildOverview(DateRange range) {
        BigDecimal quoteAmount = money(dashboardMapper.sumQuotationAmount(range.startTime(), range.endTime()));
        BigDecimal dealAmount = money(dashboardMapper.sumCompletedOrderAmount(range.startTime(), range.endTime()));
        long quotationCount = dashboardMapper.countQuotations(range.startTime(), range.endTime());
        long orderCount = dashboardMapper.countCompletedOrders(range.startTime(), range.endTime());
        long customerCount = dashboardMapper.countCompletedCustomers(range.startTime(), range.endTime());

        BigDecimal avgApprovalHours = dashboardMapper.avgApprovalHours(range.startTime(), range.endTime());
        long aiConversations = dashboardMapper.countAiConversations(range.startTime(), range.endTime());
        long aiAdopted = dashboardMapper.countAiAdoptedQuotations(range.startTime(), range.endTime());

        OverviewVO vo = new OverviewVO();
        vo.setQuoteAmount(quoteAmount);
        vo.setDealAmount(dealAmount);
        vo.setConversionRate(ratio(orderCount, quotationCount));
        vo.setAvgCustomerValue(customerCount == 0 ? ZERO_MONEY
                : dealAmount.divide(BigDecimal.valueOf(customerCount), 2, RoundingMode.HALF_UP));
        vo.setAvgApprovalHours(avgApprovalHours == null ? ZERO_MONEY
                : avgApprovalHours.setScale(2, RoundingMode.HALF_UP));
        vo.setAiAdoptionRate(ratio(aiAdopted, aiConversations));
        return vo;
    }

    private MySummaryVO buildMySummary(Long userId) {
        LocalDateTime start = dashboardAnchor.today().withDayOfMonth(1).atStartOfDay();
        LocalDateTime end = start.plusMonths(1);
        List<RecentQuotationVO> recent = dashboardMapper.selectRecentQuotations(userId);

        MySummaryVO vo = new MySummaryVO();
        vo.setMyQuotationCount(dashboardMapper.countMyQuotations(userId));
        vo.setPendingApprovalCount(dashboardMapper.countPendingApprovals(userId));
        vo.setMonthDealAmount(money(dashboardMapper.sumMyMonthDealAmount(userId, start, end)));
        vo.setRecentQuotations(recent == null ? List.of() : recent);
        return vo;
    }

    private TrendVO buildTrend(int months) {
        YearMonth endMonth = YearMonth.from(dashboardAnchor.today());
        YearMonth startMonth = endMonth.minusMonths(months - 1L);
        LocalDateTime start = startMonth.atDay(1).atStartOfDay();
        LocalDateTime end = endMonth.plusMonths(1).atDay(1).atStartOfDay();

        Map<String, BigDecimal> quoteMap = toMap(dashboardMapper.selectMonthlyQuotationAmount(start, end));
        Map<String, BigDecimal> dealMap = toMap(dashboardMapper.selectMonthlyDealAmount(start, end));

        List<String> labels = new ArrayList<>(months);
        List<BigDecimal> quoteAmounts = new ArrayList<>(months);
        List<BigDecimal> dealAmounts = new ArrayList<>(months);
        for (int i = 0; i < months; i++) {
            String label = startMonth.plusMonths(i).toString();
            labels.add(label);
            quoteAmounts.add(quoteMap.getOrDefault(label, ZERO_MONEY));
            dealAmounts.add(dealMap.getOrDefault(label, ZERO_MONEY));
        }
        TrendVO vo = new TrendVO();
        vo.setMonths(labels);
        vo.setQuoteAmounts(quoteAmounts);
        vo.setDealAmounts(dealAmounts);
        return vo;
    }

    private List<CategoryHeatVO> buildCategoryHeat(DateRange range) {
        List<CategoryHeatVO> rows = dashboardMapper.selectCategoryHeat(range.startTime(), range.endTime());
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        BigDecimal total = rows.stream()
                .map(row -> row.getAmount() == null ? ZERO : row.getAmount())
                .reduce(ZERO, BigDecimal::add);
        for (CategoryHeatVO row : rows) {
            BigDecimal amount = row.getAmount() == null ? ZERO_MONEY : row.getAmount();
            row.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
            if (row.getCategoryName() == null) {
                row.setCategoryName(UNCATEGORIZED);
            }
            row.setRatio(total.signum() == 0 ? ZERO_RATE
                    : amount.divide(total, 4, RoundingMode.HALF_UP));
        }
        return rows;
    }

    private List<RankingVO> buildRanking(int limit) {
        List<RankingVO> rows = dashboardMapper.selectRanking(limit);
        if (rows == null) {
            return List.of();
        }
        for (RankingVO row : rows) {
            row.setDealAmount(money(row.getDealAmount()));
            if (row.getOrderCount() == null) {
                row.setOrderCount(0L);
            }
        }
        return rows;
    }

    private Map<String, BigDecimal> toMap(List<MonthlyAmountVO> rows) {
        Map<String, BigDecimal> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (MonthlyAmountVO row : rows) {
            if (row.getMonth() != null) {
                map.put(row.getMonth(), money(row.getAmount()));
            }
        }
        return map;
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal ratio(long numerator, long denominator) {
        if (denominator <= 0) {
            return ZERO_RATE;
        }
        BigDecimal value = BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
        return value.compareTo(BigDecimal.ONE) > 0 ? BigDecimal.ONE.setScale(4) : value;
    }

    private DateRange resolveRange(LocalDate start, LocalDate end) {
        LocalDate safeEnd = end == null ? dashboardAnchor.today() : end;
        LocalDate safeStart = start == null ? safeEnd.minusDays(DEFAULT_RANGE_DAYS - 1L) : start;
        if (safeStart.isAfter(safeEnd)) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        return new DateRange(safeStart.atStartOfDay(), safeEnd.plusDays(1).atStartOfDay(),
                safeStart.toString() + "_" + safeEnd);
    }

    private <T> T cached(String key, TypeReference<T> type, Supplier<T> loader) {
        try {
            String json = stringRedisTemplate.opsForValue().get(key);
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, type);
            }
        } catch (Exception ignored) {
            // 缓存不可用或内容损坏时回源查询，不影响接口可用性
        }
        T value = loader.get();
        try {
            stringRedisTemplate.opsForValue().set(
                    key, objectMapper.writeValueAsString(value), CACHE_TTL);
        } catch (Exception ignored) {
            // 缓存写入失败不阻断查询
        }
        return value;
    }

    private record DateRange(LocalDateTime startTime, LocalDateTime endTime, String cacheKey) {
    }
}
