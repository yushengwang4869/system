package com.smartquote.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.CustomExchange;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * RabbitMQ 消息序列化与审批延迟队列配置。
 *
 * <p>延迟交换机依赖 rabbitmq_delayed_message_exchange 插件；消费者失败重试 3 次后进入死信队列。
 */
@Configuration
@ConditionalOnProperty(name = "smartquote.approval.mq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMQConfig {

    public static final String DELAY_EXCHANGE = "smartquote.delay";
    public static final String DEAD_LETTER_EXCHANGE = "smartquote.dlx";
    public static final String REMIND_QUEUE = "smartquote.approval.remind.queue";
    public static final String TIMEOUT_QUEUE = "smartquote.approval.timeout.queue";
    public static final String DEAD_QUEUE = "smartquote.approval.dead.queue";
    public static final String ROUTING_REMIND = "approval.remind";
    public static final String ROUTING_TIMEOUT = "approval.timeout";
    public static final String ROUTING_DEAD = "approval.dead";

    @Bean
    public MessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    /**
     * 延迟交换机、业务队列、死信交换机与死信队列声明。
     */
    @Bean
    @ConditionalOnProperty(name = "smartquote.approval.mq.enabled", havingValue = "true", matchIfMissing = true)
    public Declarables approvalMqDeclarables() {
        CustomExchange delayExchange = new CustomExchange(DELAY_EXCHANGE, "x-delayed-message",
                true, false, Map.of("x-delayed-type", "direct"));
        DirectExchange deadLetterExchange = new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);

        Queue remindQueue = QueueBuilder.durable(REMIND_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(ROUTING_DEAD)
                .build();
        Queue timeoutQueue = QueueBuilder.durable(TIMEOUT_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(ROUTING_DEAD)
                .build();
        Queue deadQueue = QueueBuilder.durable(DEAD_QUEUE).build();

        Binding remindBinding = BindingBuilder.bind(remindQueue).to(delayExchange)
                .with(ROUTING_REMIND).noargs();
        Binding timeoutBinding = BindingBuilder.bind(timeoutQueue).to(delayExchange)
                .with(ROUTING_TIMEOUT).noargs();
        Binding deadBinding = BindingBuilder.bind(deadQueue).to(deadLetterExchange)
                .with(ROUTING_DEAD);

        return new Declarables(delayExchange, deadLetterExchange,
                remindQueue, timeoutQueue, deadQueue,
                remindBinding, timeoutBinding, deadBinding);
    }
}
