FROM rabbitmq:3.13-management-alpine

# 社区延迟消息插件，版本需与 RabbitMQ 3.13.x 匹配
ARG PLUGIN_VERSION=3.13.0
ADD https://github.com/rabbitmq/rabbitmq-delayed-message-exchange/releases/download/v${PLUGIN_VERSION}/rabbitmq_delayed_message_exchange-${PLUGIN_VERSION}.ez /opt/rabbitmq/plugins/rabbitmq_delayed_message_exchange-${PLUGIN_VERSION}.ez
# ADD 远程文件默认 600，需放开为 rabbitmq 用户可读
RUN chmod 644 /opt/rabbitmq/plugins/rabbitmq_delayed_message_exchange-${PLUGIN_VERSION}.ez

COPY enabled_plugins /etc/rabbitmq/enabled_plugins
