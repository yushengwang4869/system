package com.smartquote.module.dashboard.controller;

import com.smartquote.module.dashboard.service.DashboardService;
import com.smartquote.module.dashboard.vo.CategoryHeatVO;
import com.smartquote.module.dashboard.vo.MySummaryVO;
import com.smartquote.module.dashboard.vo.OverviewVO;
import com.smartquote.module.dashboard.vo.RankingVO;
import com.smartquote.module.dashboard.vo.TrendVO;
import com.smartquote.module.system.mapper.SysOperationLogMapper;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 大屏接口路由、参数与权限集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private DashboardService dashboardService;
    @MockitoBean
    private SysPermissionMapper permissionMapper;
    @MockitoBean
    private SysOperationLogMapper operationLogMapper;
    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    private String managerAuthorization;
    private String salesAuthorization;
    private String viewerAuthorization;

    @BeforeEach
    void setUp() {
        managerAuthorization = "Bearer " + jwtUtil.generate(7L, "manager", "MANAGER");
        salesAuthorization = "Bearer " + jwtUtil.generate(5L, "sales", "SALES");
        viewerAuthorization = "Bearer " + jwtUtil.generate(2L, "demo", "VIEWER");
        when(permissionMapper.selectCodesByRole(anyString())).thenAnswer(invocation ->
                switch ((String) invocation.getArgument(0)) {
            case "MANAGER" -> List.of("dashboard:view", "dashboard:personal");
            case "SALES" -> List.of("dashboard:personal");
            case "VIEWER" -> List.of("dashboard:view", "dashboard:personal");
            default -> List.of();
        });
    }

    @Test
    void shouldExposeDashboardAggregationsWithViewPermission() throws Exception {
        when(dashboardService.overview(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(new OverviewVO());
        when(dashboardService.trend(12)).thenReturn(trend());
        when(dashboardService.categoryHeat(any(), any())).thenReturn(List.of(new CategoryHeatVO()));
        when(dashboardService.ranking(10)).thenReturn(List.of(new RankingVO()));

        mockMvc.perform(get("/api/v1/dashboard/overview?start=2026-11-01&end=2026-11-30")
                        .header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/dashboard/trend?months=12")
                        .header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.months[0]").value("2026-11"));
        mockMvc.perform(get("/api/v1/dashboard/category-heat")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
        mockMvc.perform(get("/api/v1/dashboard/ranking?limit=10")
                        .header(HttpHeaders.AUTHORIZATION, viewerAuthorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void shouldRejectSalesForGlobalDashboardButAllowPersonalSummary() throws Exception {
        when(dashboardService.mySummary()).thenReturn(new MySummaryVO());

        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(get("/api/v1/dashboard/my-summary")
                        .header(HttpHeaders.AUTHORIZATION, salesAuthorization))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRequireLoginForPersonalSummary() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/my-summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectMalformedDateParameter() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/overview?start=bad-date")
                        .header(HttpHeaders.AUTHORIZATION, managerAuthorization))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(40001));
    }

    private TrendVO trend() {
        TrendVO trend = new TrendVO();
        trend.setMonths(List.of("2026-11"));
        trend.setQuoteAmounts(List.of());
        trend.setDealAmounts(List.of());
        return trend;
    }
}
