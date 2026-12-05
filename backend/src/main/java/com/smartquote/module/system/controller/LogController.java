package com.smartquote.module.system.controller;

import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.system.service.LogService;
import com.smartquote.module.system.vo.OperationLogVO;
import com.smartquote.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * 操作日志查询接口，仅 ADMIN 可用。
 */
@RestController
@RequestMapping("/api/v1/logs")
@RequiredArgsConstructor
@RequirePermission("system:log")
public class LogController {

    private final LogService logService;

    @GetMapping
    public Result<PageResult<OperationLogVO>> page(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime end,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(logService.page(module, userId, start, end, page, size));
    }
}
