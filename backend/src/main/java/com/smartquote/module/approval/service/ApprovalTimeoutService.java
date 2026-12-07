package com.smartquote.module.approval.service;

import com.smartquote.module.approval.entity.ApprovalFlow;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.mapper.ApprovalFlowMapper;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.mq.ApprovalMessage;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 审批提醒与超时的消息处理。重复投递时按任务与审批流状态幂等跳过。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalTimeoutService {

    private final ApprovalTaskMapper approvalTaskMapper;
    private final ApprovalFlowMapper approvalFlowMapper;
    private final QuotationMapper quotationMapper;
    private final NotificationService notificationService;

    /**
     * 24h 提醒：仅当前步骤、任务与流程均为 PENDING 时生成一次提醒通知。
     */
    @Transactional
    public void handleRemind(ApprovalMessage message) {
        ApprovalTask task = approvalTaskMapper.selectById(message.taskId());
        ApprovalFlow flow = approvalFlowMapper.selectById(message.flowId());
        if (!activeCurrentStep(task, flow)) {
            return;
        }
        if (notificationService.exists(task.getApproverId(), "APPROVAL_TODO", "APPROVAL_REMIND", task.getId())) {
            return;
        }
        Quotation quotation = quotationMapper.selectById(flow.getBizId());
        String quoteNo = quotation == null ? "" : quotation.getQuoteNo();
        notificationService.create(task.getApproverId(), "审批待办提醒",
                "报价 " + quoteNo + " 仍在等待您审批，请及时处理。",
                "APPROVAL_TODO", "APPROVAL_REMIND", task.getId());
    }

    /**
     * 48h 超时：任务、审批流与报价均置为 TIMEOUT，并通知申请人。
     */
    @Transactional
    public void handleTimeout(ApprovalMessage message) {
        ApprovalTask task = approvalTaskMapper.selectById(message.taskId());
        ApprovalFlow flow = approvalFlowMapper.selectById(message.flowId());
        if (!activeCurrentStep(task, flow)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        task.setAction("TIMEOUT");
        task.setActedAt(now);
        approvalTaskMapper.updateById(task);

        flow.setStatus("TIMEOUT");
        flow.setUpdatedAt(now);
        approvalFlowMapper.updateById(flow);

        Quotation quotation = quotationMapper.selectById(flow.getBizId());
        String quoteNo = quotation == null ? "" : quotation.getQuoteNo();
        if (quotation != null && "PENDING".equals(quotation.getStatus())) {
            quotation.setStatus("TIMEOUT");
            quotation.setUpdatedAt(now);
            quotationMapper.updateById(quotation);
        }
        notificationService.create(flow.getApplicantId(), "审批已超时",
                "报价 " + quoteNo + " 审批超时，请修改后重新提交。",
                "APPROVAL_RESULT", "QUOTATION", flow.getBizId());
    }

    private boolean activeCurrentStep(ApprovalTask task, ApprovalFlow flow) {
        if (task == null || flow == null) {
            return false;
        }
        return "PENDING".equals(task.getAction())
                && "PENDING".equals(flow.getStatus())
                && task.getStepNo() != null
                && task.getStepNo().equals(flow.getCurrentStep());
    }
}
