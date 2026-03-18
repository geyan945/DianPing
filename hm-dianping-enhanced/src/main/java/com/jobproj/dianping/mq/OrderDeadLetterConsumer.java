package com.jobproj.dianping.mq;

import com.jobproj.dianping.config.RabbitMqConfig;
import com.jobproj.dianping.service.OrderDeadLetterService;
import com.jobproj.dianping.service.VoucherSeckillService;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderDeadLetterConsumer {

    private final VoucherSeckillService voucherSeckillService;
    private final OrderDeadLetterService orderDeadLetterService;

    @RabbitListener(queues = RabbitMqConfig.ORDER_DLX_QUEUE)
    public void handleDeadLetter(OrderCreateMessage payload, Message message, Channel channel) throws IOException {
        voucherSeckillService.rollbackReservation(payload.getVoucherId(), payload.getUserId());
        orderDeadLetterService.recordRolledBack(payload, "message entered dead letter queue and reservation rolled back");
        channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
    }
}