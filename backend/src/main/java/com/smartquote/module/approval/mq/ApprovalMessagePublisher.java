package com.smartquote.module.approval.mq;

import java.time.LocalDateTime;

/**
 * 审批延迟消息发布抽象：RabbitMQ 延迟队列或本地空实现（由定时任务接管）。
 */
public interface ApprovalMessagePublisher {

    void publishRemind(Long taskId, Long flowId, LocalDateTime deadline);

    void publishTimeout(Long taskId, Long flowId, LocalDateTime deadline);
}
