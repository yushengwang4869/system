package com.smartquote.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.mapper.ApprovalTaskMapper;
import com.smartquote.module.approval.mq.ApprovalMessage;
import com.smartquote.module.approval.service.ApprovalTimeoutService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 轻量部署下的审批提醒与超时扫描，替代 RabbitMQ 延迟消息。
 *
 * <p>处理逻辑复用 {@link ApprovalTimeoutService}，两者均按任务与流程状态幂等，可重复扫描。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "smartquote.approval.scheduler.enabled", havingValue = "true")
public class ApprovalDeadlineJob {

    private final ApprovalTaskMapper approvalTaskMapper;
    private final ApprovalTimeoutService approvalTimeoutService;

    @Value("${smartquote.approval.remind-delay:PT24H}")
    private Duration remindDelay = Duration.ofHours(24);

    @Scheduled(fixedDelayString = "${smartquote.approval.scheduler.interval-ms:60000}")
    public void scan() {
        LocalDateTime now = LocalDateTime.now();
        List<ApprovalTask> tasks = approvalTaskMapper.selectList(new LambdaQueryWrapper<ApprovalTask>()
                .eq(ApprovalTask::getAction, "PENDING")
                .isNotNull(ApprovalTask::getDeadline)
                .le(ApprovalTask::getDeadline, now.plus(remindDelay)));
        for (ApprovalTask task : tasks) {
            ApprovalMessage message = new ApprovalMessage(task.getId(), task.getFlowId(), null);
            try {
                if (!task.getDeadline().isAfter(now)) {
                    approvalTimeoutService.handleTimeout(message);
                } else if (!task.getDeadline().isAfter(now.plus(remindDelay))) {
                    approvalTimeoutService.handleRemind(message);
                }
            } catch (Exception ex) {
                log.warn("审批截止扫描处理失败 taskId={}, flowId={}", task.getId(), task.getFlowId(), ex);
            }
        }
    }
}
