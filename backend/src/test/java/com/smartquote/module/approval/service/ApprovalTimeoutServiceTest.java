package com.smartquote.module.approval.service;

import com.smartquote.module.approval.entity.ApprovalFlow;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.mapper.ApprovalFlowMapper;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.mq.ApprovalMessage;
import com.smartquote.module.notification.service.NotificationService;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.mapper.QuotationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApprovalTimeoutServiceTest {

    @Mock
    private ApprovalTaskMapper approvalTaskMapper;
    @Mock
    private ApprovalFlowMapper approvalFlowMapper;
    @Mock
    private QuotationMapper quotationMapper;
    @Mock
    private NotificationService notificationService;

    private ApprovalTimeoutService service;

    @BeforeEach
    void setUp() {
        service = new ApprovalTimeoutService(approvalTaskMapper, approvalFlowMapper, quotationMapper,
                notificationService);
    }

    @Test
    void shouldCreateReminderOnceForCurrentStep() {
        ApprovalTask task = task("PENDING", 1);
        ApprovalFlow flow = flow("PENDING", 1);
        when(approvalTaskMapper.selectById(101L)).thenReturn(task);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(notificationService.exists(7L, "APPROVAL_TODO", "APPROVAL_REMIND", 101L)).thenReturn(false);
        when(quotationMapper.selectById(20L)).thenReturn(quotation());

        service.handleRemind(message());

        verify(notificationService).create(eq(7L), eq("审批待办提醒"), contains("Q20261204000001"),
                eq("APPROVAL_TODO"), eq("APPROVAL_REMIND"), eq(101L));
    }

    @Test
    void shouldSkipReminderWhenAlreadyNotified() {
        when(approvalTaskMapper.selectById(101L)).thenReturn(task("PENDING", 1));
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow("PENDING", 1));
        when(notificationService.exists(7L, "APPROVAL_TODO", "APPROVAL_REMIND", 101L)).thenReturn(true);

        service.handleRemind(message());

        verify(notificationService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldTimeoutTaskFlowAndQuotation() {
        ApprovalTask task = task("PENDING", 1);
        ApprovalFlow flow = flow("PENDING", 1);
        Quotation quotation = quotation();
        when(approvalTaskMapper.selectById(101L)).thenReturn(task);
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow);
        when(quotationMapper.selectById(20L)).thenReturn(quotation);

        service.handleTimeout(message());

        assertThat(task.getAction()).isEqualTo("TIMEOUT");
        assertThat(task.getActedAt()).isNotNull();
        assertThat(flow.getStatus()).isEqualTo("TIMEOUT");
        assertThat(quotation.getStatus()).isEqualTo("TIMEOUT");
        verify(approvalTaskMapper).updateById(task);
        verify(approvalFlowMapper).updateById(flow);
        verify(quotationMapper).updateById(quotation);
        verify(notificationService).create(eq(5L), eq("审批已超时"), contains("Q20261204000001"),
                eq("APPROVAL_RESULT"), eq("QUOTATION"), eq(20L));
    }

    @Test
    void shouldIgnoreStaleTimeoutMessage() {
        when(approvalTaskMapper.selectById(101L)).thenReturn(task("PENDING", 1));
        when(approvalFlowMapper.selectById(50L)).thenReturn(flow("PENDING", 2));

        service.handleTimeout(message());

        verify(approvalTaskMapper, never()).updateById(any(ApprovalTask.class));
        verify(quotationMapper, never()).selectById(any());
    }

    private ApprovalMessage message() {
        return new ApprovalMessage(101L, 50L, "2026-12-06 16:00:00");
    }

    private ApprovalTask task(String action, int stepNo) {
        ApprovalTask task = new ApprovalTask();
        task.setId(101L);
        task.setFlowId(50L);
        task.setStepNo(stepNo);
        task.setApproverRole("MANAGER");
        task.setApproverId(7L);
        task.setAction(action);
        task.setCreatedAt(LocalDateTime.now().minusHours(24));
        return task;
    }

    private ApprovalFlow flow(String status, int currentStep) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(50L);
        flow.setBizType("QUOTATION");
        flow.setBizId(20L);
        flow.setApplicantId(5L);
        flow.setStatus(status);
        flow.setCurrentStep(currentStep);
        flow.setTotalSteps(2);
        return flow;
    }

    private Quotation quotation() {
        Quotation quotation = new Quotation();
        quotation.setId(20L);
        quotation.setQuoteNo("Q20261204000001");
        quotation.setStatus("PENDING");
        return quotation;
    }
}
