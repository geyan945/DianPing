package com.jobproj.dianping.mq;

import com.jobproj.dianping.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCreateProducer {

    private final RabbitTemplate rabbitTemplate;

    public void sendOrderCreateMessage(OrderCreateMessage message) {
        CorrelationData correlationData = new CorrelationData(String.valueOf(message.getOrderId()));
        correlationData.getFuture().whenComplete((confirm, ex) -> {
            if (ex != null) {
                log.error("rabbitmq publish confirm failed, orderId={}", message.getOrderId(), ex);
                return;
            }
            if (confirm == null || !confirm.isAck()) {
                log.error("rabbitmq publish not acked, orderId={}, reason={}", message.getOrderId(), confirm == null ? "unknown" : confirm.getReason());
            }
        });
        rabbitTemplate.convertAndSend(RabbitMqConfig.ORDER_EXCHANGE, RabbitMqConfig.ORDER_ROUTING_KEY, message, correlationData);
    }
}