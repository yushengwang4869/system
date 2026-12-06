package com.smartquote.module.customer.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.customer.dto.OpportunitySaveReq;
import com.smartquote.module.customer.dto.StageChangeReq;
import com.smartquote.module.customer.service.CustomerService;
import com.smartquote.module.customer.vo.OpportunityVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商机管理接口。
 */
@RestController
@RequestMapping("/api/v1/opportunities")
@RequiredArgsConstructor
@RequirePermission("customer:view")
public class OpportunityController {

    private final CustomerService customerService;

    @GetMapping
    public Result<PageResult<OpportunityVO>> page(@RequestParam(required = false) Long customerId,
                                                  @RequestParam(required = false) String stage,
                                                  @RequestParam(required = false) Long ownerId,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return Result.ok(customerService.opportunityPage(customerId, stage, ownerId, page, size));
    }

    @PostMapping
    @RequirePermission("customer:opportunity")
    @OperLog(module = "客户管理", action = "新增商机")
    public Result<Long> create(@Valid @RequestBody OpportunitySaveReq request) {
        return Result.ok(customerService.createOpportunity(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("customer:opportunity")
    @OperLog(module = "客户管理", action = "编辑商机")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody OpportunitySaveReq request) {
        customerService.updateOpportunity(id, request);
        return Result.ok();
    }

    @PutMapping("/{id}/stage")
    @RequirePermission("customer:opportunity")
    @OperLog(module = "客户管理", action = "变更商机阶段")
    public Result<Void> updateStage(@PathVariable Long id, @Valid @RequestBody StageChangeReq request) {
        customerService.updateOpportunityStage(id, request.getStage());
        return Result.ok();
    }
}
