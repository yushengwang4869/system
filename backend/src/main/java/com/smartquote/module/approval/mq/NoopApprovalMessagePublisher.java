package com.smartquote.module.approval.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 不部署 RabbitMQ 时的空实现，提醒与超时由 ApprovalDeadlineJob 定时扫描处理。
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "smartquote.approval.mq.enabled", havingValue = "false")
public class NoopApprovalMessagePublisher implements ApprovalMessagePublisher {

    @Override
    public void publishRemind(Long taskId, Long flowId, LocalDateTime deadline) {
        log.debug("MQ 未启用，跳过提醒消息 taskId={}, flowId={}", taskId, flowId);
    }

    @Override
    public void publishTimeout(Long taskId, Long flowId, LocalDateTime deadline) {
        log.debug("MQ 未启用，跳过超时消息 taskId={}, flowId={}", taskId, flowId);
    }
}
