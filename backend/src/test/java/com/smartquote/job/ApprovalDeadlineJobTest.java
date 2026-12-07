package com.smartquote.job;

import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.service.ApprovalTimeoutService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApprovalDeadlineJobTest {

    @Mock
    private ApprovalTaskMapper approvalTaskMapper;

    @Mock
    private ApprovalTimeoutService approvalTimeoutService;

    @InjectMocks
    private ApprovalDeadlineJob approvalDeadlineJob;

    @Test
    void shouldHandleOverdueAndRemindTasks() {
        ApprovalTask overdue = task(1L, LocalDateTime.now().minusMinutes(1));
        ApprovalTask nearDeadline = task(2L, LocalDateTime.now().plusHours(23));
        when(approvalTaskMapper.selectList(any())).thenReturn(List.of(overdue, nearDeadline));

        approvalDeadlineJob.scan();

        verify(approvalTimeoutService).handleTimeout(any());
        verify(approvalTimeoutService).handleRemind(any());
    }

    private ApprovalTask task(Long id, LocalDateTime deadline) {
        ApprovalTask task = new ApprovalTask();
        task.setId(id);
        task.setFlowId(id + 100);
        task.setAction("PENDING");
        task.setDeadline(deadline);
        return task;
    }
}
