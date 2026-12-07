package com.smartquote.module.order.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.order.dto.OrderStatusReq;
import com.smartquote.module.order.service.OrderExportService;
import com.smartquote.module.order.service.OrderService;
import com.smartquote.module.order.vo.OrderDetailVO;
import com.smartquote.module.order.vo.OrderListItemVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 订单查询、状态流转与导出接口。
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@RequirePermission("order:view")
public class OrderController {

    private final OrderService orderService;
    private final OrderExportService orderExportService;

    @GetMapping
    public Result<PageResult<OrderListItemVO>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(orderService.page(status, customerId, start, end, page, size));
    }

    @GetMapping("/{id}")
    public Result<OrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    @PutMapping("/{id}/status")
    @RequirePermission("order:update")
    @OperLog(module = "订单管理", action = "更新订单状态")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody OrderStatusReq request) {
        orderService.updateStatus(id, request.getToStatus(), request.getRemark());
        return Result.ok();
    }

    @GetMapping("/{id}/export")
    @RequirePermission("order:export")
    @OperLog(module = "订单管理", action = "导出订单")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        return orderExportService.respond(orderService.detail(id));
    }
}
