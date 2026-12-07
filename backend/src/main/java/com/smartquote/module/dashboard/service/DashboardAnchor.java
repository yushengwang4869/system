package com.smartquote.module.dashboard.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 大屏统计基准日。配置固定日期后，默认区间与月度趋势始终以该日为准，避免演示数据随时间流逝而清空。
 */
@Component
public class DashboardAnchor {

    private final LocalDate fixedDate;

    public DashboardAnchor(@Value("${smartquote.dashboard.anchor-date:}") String anchorDate) {
        this.fixedDate = anchorDate == null || anchorDate.isBlank() ? null : LocalDate.parse(anchorDate.trim());
    }

    public LocalDate today() {
        return fixedDate == null ? LocalDate.now() : fixedDate;
    }
}
