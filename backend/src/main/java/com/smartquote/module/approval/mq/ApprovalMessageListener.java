package com.smartquote.module.approval.mq;

import com.smartquote.config.RabbitMQConfig;
import com.smartquote.module.approval.service.ApprovalTimeoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 审批延迟消息消费者：提醒与超时均需幂等处理。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "smartquote.approval.mq.enabled", havingValue = "true", matchIfMissing = true)
public class ApprovalMessageListener {

    private final ApprovalTimeoutService approvalTimeoutService;

    @RabbitListener(queues = RabbitMQConfig.REMIND_QUEUE)
    public void onRemind(ApprovalMessage message) {
        approvalTimeoutService.handleRemind(message);
    }

    @RabbitListener(queues = RabbitMQConfig.TIMEOUT_QUEUE)
    public void onTimeout(ApprovalMessage message) {
        approvalTimeoutService.handleTimeout(message);
    }
}
