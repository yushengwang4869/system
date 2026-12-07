package com.smartquote.module.quotation.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.approval.dto.ApprovalActionReq;
import com.smartquote.module.approval.service.ApprovalService;
import com.smartquote.module.approval.vo.ApprovalFlowVO;
import com.smartquote.module.order.dto.OrderConvertReq;
import com.smartquote.module.order.service.OrderService;
import com.smartquote.module.order.vo.OrderDetailVO;
import com.smartquote.module.quotation.dto.QuotationItemSaveReq;
import com.smartquote.module.quotation.dto.QuotationSaveReq;
import com.smartquote.module.quotation.dto.ShareCreateReq;
import com.smartquote.module.quotation.dto.VersionCreateReq;
import com.smartquote.module.quotation.service.QuotationExportService;
import com.smartquote.module.quotation.service.QuotationService;
import com.smartquote.module.quotation.service.QuotationShareService;
import com.smartquote.module.quotation.vo.QuotationCompareVO;
import com.smartquote.module.quotation.vo.QuotationDetailVO;
import com.smartquote.module.quotation.vo.QuotationItemVO;
import com.smartquote.module.quotation.vo.QuotationListItemVO;
import com.smartquote.module.quotation.vo.ShareVO;
import com.smartquote.module.quotation.vo.VersionDiffVO;
import com.smartquote.module.quotation.vo.VersionVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 报价单与明细接口。
 */
@RestController
@RequestMapping("/api/v1/quotations")
@RequiredArgsConstructor
@RequirePermission("quotation:view")
public class QuotationController {

    private final QuotationService quotationService;
    private final QuotationExportService quotationExportService;
    private final QuotationShareService quotationShareService;
    private final ApprovalService approvalService;
    private final OrderService orderService;

    @GetMapping
    public Result<PageResult<QuotationListItemVO>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(quotationService.page(status, customerId, keyword, start, end, page, size));
    }

    @GetMapping("/compare")
    public Result<QuotationCompareVO> compare(@RequestParam List<Long> ids) {
        return Result.ok(quotationService.compareQuotations(ids));
    }

    @GetMapping("/{id}")
    public Result<QuotationDetailVO> detail(@PathVariable Long id) {
        return Result.ok(quotationService.detail(id));
    }

    @PostMapping
    @RequirePermission("quotation:create")
    @OperLog(module = "报价管理", action = "新建报价")
    public Result<QuotationDetailVO> create(@Valid @RequestBody QuotationSaveReq request) {
        return Result.ok(quotationService.create(request));
    }

    @PostMapping("/{id}/copy")
    @RequirePermission("quotation:create")
    @OperLog(module = "报价管理", action = "复制报价")
    public Result<QuotationDetailVO> copy(@PathVariable Long id) {
        return Result.ok(quotationService.copy(id));
    }

    @PutMapping("/{id}")
    @RequirePermission("quotation:update")
    @OperLog(module = "报价管理", action = "编辑报价")
    public Result<QuotationDetailVO> update(@PathVariable Long id,
                                            @Valid @RequestBody QuotationSaveReq request) {
        return Result.ok(quotationService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("quotation:delete")
    @OperLog(module = "报价管理", action = "删除报价")
    public Result<Void> delete(@PathVariable Long id) {
        quotationService.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/items")
    @RequirePermission("quotation:update")
    @OperLog(module = "报价管理", action = "新增报价明细")
    public Result<QuotationItemVO> addItem(@PathVariable Long id,
                                           @Valid @RequestBody QuotationItemSaveReq request) {
        return Result.ok(quotationService.addItem(id, request));
    }

    @PutMapping("/{id}/items/{itemId}")
    @RequirePermission("quotation:update")
    @OperLog(module = "报价管理", action = "编辑报价明细")
    public Result<QuotationItemVO> updateItem(@PathVariable Long id, @PathVariable Long itemId,
                                              @Valid @RequestBody QuotationItemSaveReq request) {
        return Result.ok(quotationService.updateItem(id, itemId, request));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @RequirePermission("quotation:update")
    @OperLog(module = "报价管理", action = "删除报价明细")
    public Result<Void> deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        quotationService.deleteItem(id, itemId);
        return Result.ok();
    }

    @PostMapping("/{id}/versions")
    @RequirePermission("quotation:update")
    @OperLog(module = "报价管理", action = "生成报价版本")
    public Result<VersionVO> createVersion(@PathVariable Long id,
                                           @Valid @RequestBody(required = false) VersionCreateReq request) {
        return Result.ok(quotationService.createVersion(id, request == null ? null : request.getChangeSummary()));
    }

    @GetMapping("/{id}/versions")
    public Result<List<VersionVO>> listVersions(@PathVariable Long id) {
        return Result.ok(quotationService.listVersions(id));
    }

    @GetMapping("/{id}/versions/compare")
    public Result<VersionDiffVO> compareVersions(@PathVariable Long id,
                                                 @RequestParam Integer from,
                                                 @RequestParam Integer to) {
        return Result.ok(quotationService.compareVersions(id, from, to));
    }

    @PostMapping("/{id}/versions/{no}/rollback")
    @RequirePermission("quotation:create")
    @OperLog(module = "报价管理", action = "回滚报价版本")
    public Result<QuotationDetailVO> rollback(@PathVariable Long id, @PathVariable Integer no) {
        return Result.ok(quotationService.rollback(id, no));
    }

    @PostMapping("/{id}/share")
    @RequirePermission("quotation:share")
    @OperLog(module = "报价管理", action = "分享报价")
    public Result<ShareVO> share(@PathVariable Long id,
                                 @Valid @RequestBody(required = false) ShareCreateReq request) {
        return Result.ok(quotationShareService.create(id, request));
    }

    @PostMapping("/{id}/submit-approval")
    @RequirePermission("quotation:submit")
    @OperLog(module = "报价管理", action = "提交审批")
    public Result<ApprovalFlowVO> submitApproval(@PathVariable Long id,
                                                 @Valid @RequestBody(required = false) ApprovalActionReq request) {
        return Result.ok(approvalService.submitApproval(id, request == null ? null : request.getComment()));
    }

    @PostMapping("/{id}/convert-order")
    @RequirePermission("quotation:convert")
    @OperLog(module = "报价管理", action = "转订单")
    public Result<OrderDetailVO> convertOrder(@PathVariable Long id,
                                              @Valid @RequestBody(required = false) OrderConvertReq request) {
        return Result.ok(orderService.convert(id, request == null ? null : request.getRemark()));
    }

    @GetMapping("/{id}/export")
    @RequirePermission("quotation:export")
    @OperLog(module = "报价管理", action = "导出报价")
    public ResponseEntity<byte[]> export(@PathVariable Long id, @RequestParam String format) {
        return quotationExportService.respond(quotationService.detail(id), format);
    }
}
