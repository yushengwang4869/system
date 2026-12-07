package com.smartquote.module.dashboard.controller;

import com.smartquote.common.result.Result;
import com.smartquote.module.dashboard.service.DashboardService;
import com.smartquote.module.dashboard.vo.CategoryHeatVO;
import com.smartquote.module.dashboard.vo.MySummaryVO;
import com.smartquote.module.dashboard.vo.OverviewVO;
import com.smartquote.module.dashboard.vo.RankingVO;
import com.smartquote.module.dashboard.vo.TrendVO;
import com.smartquote.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 经营大屏与个人看板接口。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    @RequirePermission("dashboard:view")
    public Result<OverviewVO> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(dashboardService.overview(start, end));
    }

    @GetMapping("/my-summary")
    public Result<MySummaryVO> mySummary() {
        return Result.ok(dashboardService.mySummary());
    }

    @GetMapping("/trend")
    @RequirePermission("dashboard:view")
    public Result<TrendVO> trend(@RequestParam(required = false) Integer months) {
        return Result.ok(dashboardService.trend(months));
    }

    @GetMapping("/category-heat")
    @RequirePermission("dashboard:view")
    public Result<List<CategoryHeatVO>> categoryHeat(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(dashboardService.categoryHeat(start, end));
    }

    @GetMapping("/ranking")
    @RequirePermission("dashboard:view")
    public Result<List<RankingVO>> ranking(@RequestParam(required = false) Integer limit) {
        return Result.ok(dashboardService.ranking(limit));
    }
}
