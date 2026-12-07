package com.smartquote.module.approval.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.approval.dto.ApprovalActionReq;
import com.smartquote.module.approval.service.ApprovalService;
import com.smartquote.module.approval.vo.ApprovalFlowDetailVO;
import com.smartquote.module.approval.vo.ApprovalFlowVO;
import com.smartquote.module.approval.vo.ApprovalTaskVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审批待办、审批动作与审批流详情接口。
 */
@RestController
@RequestMapping("/api/v1/approvals")
@RequiredArgsConstructor
@RequirePermission("approval:view")
public class ApprovalController {

    private final ApprovalService approvalService;

    @GetMapping("/todo")
    public Result<PageResult<ApprovalTaskVO>> todo(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return Result.ok(approvalService.todoPage(page, size));
    }

    @GetMapping("/done")
    public Result<PageResult<ApprovalTaskVO>> done(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return Result.ok(approvalService.donePage(page, size));
    }

    @PostMapping("/{taskId}/approve")
    @RequirePermission("approval:approve")
    @OperLog(module = "审批管理", action = "审批通过")
    public Result<Void> approve(@PathVariable Long taskId,
                                @Valid @RequestBody(required = false) ApprovalActionReq request) {
        approvalService.approve(taskId, request == null ? null : request.getComment());
        return Result.ok();
    }

    @PostMapping("/{taskId}/reject")
    @RequirePermission("approval:reject")
    @OperLog(module = "审批管理", action = "审批驳回")
    public Result<Void> reject(@PathVariable Long taskId,
                               @Valid @RequestBody ApprovalActionReq request) {
        approvalService.reject(taskId, request.getComment());
        return Result.ok();
    }

    @GetMapping("/flows/{flowId}")
    public Result<ApprovalFlowDetailVO> flowDetail(@PathVariable Long flowId) {
        return Result.ok(approvalService.flowDetail(flowId));
    }
}
