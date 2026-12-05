package com.smartquote.module.system.controller;

import com.smartquote.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查，用于确认应用启动成功，不依赖数据库与中间件。
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @GetMapping
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", "smartquote-backend");
        data.put("time", LocalDateTime.now().format(TIME_FORMATTER));
        return Result.ok(data);
    }
}
