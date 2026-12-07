package com.smartquote.module.approval.mq;

import com.smartquote.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 发送审批提醒与超时延迟消息。MQ 不可用时仅记录告警，不阻断审批业务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "smartquote.approval.mq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitApprovalMessagePublisher implements ApprovalMessagePublisher {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RabbitTemplate rabbitTemplate;

    @Value("${smartquote.approval.remind-delay:PT24H}")
    private Duration remindDelay = Duration.ofHours(24);

    @Value("${smartquote.approval.timeout-delay:PT48H}")
    private Duration timeoutDelay = Duration.ofHours(48);

    @Override
    public void publishRemind(Long taskId, Long flowId, LocalDateTime deadline) {
        send(RabbitMQConfig.ROUTING_REMIND, taskId, flowId, deadline, remindDelay.toMillis());
    }

    @Override
    public void publishTimeout(Long taskId, Long flowId, LocalDateTime deadline) {
        send(RabbitMQConfig.ROUTING_TIMEOUT, taskId, flowId, deadline, timeoutDelay.toMillis());
    }

    private void send(String routingKey, Long taskId, Long flowId, LocalDateTime deadline, long delayMillis) {
        ApprovalMessage payload = new ApprovalMessage(taskId, flowId,
                deadline == null ? null : deadline.format(DATE_TIME));
        try {
            MessagePostProcessor processor = message -> {
                message.getMessageProperties().setHeader("x-delay", delayMillis);
                return message;
            };
            rabbitTemplate.convertAndSend(RabbitMQConfig.DELAY_EXCHANGE, routingKey, payload, processor);
        } catch (AmqpException ex) {
            log.warn("审批延迟消息发送失败 routingKey={}, taskId={}, flowId={}", routingKey, taskId, flowId, ex);
        }
    }
}
