package com.smartquote.module.approval.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.Result;
import com.smartquote.module.approval.dto.DiscountPolicySaveReq;
import com.smartquote.module.approval.service.DiscountPolicyService;
import com.smartquote.module.approval.vo.DiscountPolicyVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 折扣策略查询与维护接口。
 */
@RestController
@RequestMapping("/api/v1/discount-policies")
@RequiredArgsConstructor
@RequirePermission("approval:policy")
public class DiscountPolicyController {

    private final DiscountPolicyService discountPolicyService;

    @GetMapping
    public Result<List<DiscountPolicyVO>> list() {
        return Result.ok(discountPolicyService.list());
    }

    @PutMapping("/{id}")
    @OperLog(module = "审批管理", action = "修改折扣策略")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody DiscountPolicySaveReq request) {
        discountPolicyService.update(id, request);
        return Result.ok();
    }
}
