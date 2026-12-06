package com.smartquote.module.customer.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.customer.dto.CustomerSaveReq;
import com.smartquote.module.customer.dto.FollowUpSaveReq;
import com.smartquote.module.customer.service.CustomerService;
import com.smartquote.module.customer.vo.Customer360VO;
import com.smartquote.module.customer.vo.CustomerVO;
import com.smartquote.module.customer.vo.FollowUpVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户管理接口。
 */
@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@RequirePermission("customer:view")
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping
    public Result<PageResult<CustomerVO>> page(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String level,
                                               @RequestParam(required = false) Long ownerId,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        return Result.ok(customerService.page(keyword, level, ownerId, page, size));
    }

    @GetMapping("/{id}/360")
    public Result<Customer360VO> view360(@PathVariable Long id) {
        return Result.ok(customerService.view360(id));
    }

    @PostMapping
    @RequirePermission("customer:create")
    @OperLog(module = "客户管理", action = "新增客户")
    public Result<Long> create(@Valid @RequestBody CustomerSaveReq request) {
        return Result.ok(customerService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("customer:update")
    @OperLog(module = "客户管理", action = "编辑客户")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CustomerSaveReq request) {
        customerService.update(id, request);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("customer:delete")
    @OperLog(module = "客户管理", action = "删除客户")
    public Result<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return Result.ok();
    }

    @GetMapping("/{id}/follow-ups")
    public Result<PageResult<FollowUpVO>> followUps(@PathVariable Long id,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "10") long size) {
        return Result.ok(customerService.followUpPage(id, page, size));
    }

    @PostMapping("/{id}/follow-ups")
    @RequirePermission("customer:follow")
    @OperLog(module = "客户管理", action = "新增跟进")
    public Result<Long> createFollowUp(@PathVariable Long id, @Valid @RequestBody FollowUpSaveReq request) {
        return Result.ok(customerService.createFollowUp(id, request));
    }
}
