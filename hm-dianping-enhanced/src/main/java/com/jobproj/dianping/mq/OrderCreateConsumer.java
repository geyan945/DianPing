package com.jobproj.dianping.mq;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.config.RabbitMqConfig;
import com.jobproj.dianping.service.VoucherOrderService;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderCreateConsumer {

    private final VoucherOrderService voucherOrderService;
    private final StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = RabbitMqConfig.ORDER_QUEUE)
    public void handleOrderCreate(OrderCreateMessage payload, Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        String dedupKey = RedisKeys.ORDER_DEDUP_PREFIX + payload.getOrderId();
        Boolean accepted = stringRedisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(12));
        if (Boolean.FALSE.equals(accepted)) {
            channel.basicAck(deliveryTag, false);
            return;
        }

        try {
            voucherOrderService.createVoucherOrder(payload);
            channel.basicAck(deliveryTag, false);
        } catch (DataIntegrityViolationException e) {
            channel.basicAck(deliveryTag, false);
        } catch (BizException e) {
            if (e.getCode() == ErrorCode.REPEAT_ORDER || e.getCode() == ErrorCode.SECKILL_STOCK_NOT_ENOUGH) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            stringRedisTemplate.delete(dedupKey);
            throw e;
        } catch (Exception e) {
            stringRedisTemplate.delete(dedupKey);
            throw e;
        }
    }
}