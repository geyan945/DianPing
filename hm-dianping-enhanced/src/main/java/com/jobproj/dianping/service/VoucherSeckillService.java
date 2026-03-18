package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.common.util.RedisIdWorker;
import com.jobproj.dianping.common.util.UserContext;
import com.jobproj.dianping.dto.SeckillOrderResponse;
import com.jobproj.dianping.entity.SeckillVoucher;
import com.jobproj.dianping.mq.OrderCreateMessage;
import com.jobproj.dianping.mq.OrderCreateProducer;
import com.jobproj.dianping.repository.SeckillVoucherRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VoucherSeckillService {

    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
    private static final DefaultRedisScript<Long> ROLLBACK_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("lua/seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);

        ROLLBACK_SCRIPT = new DefaultRedisScript<>();
        ROLLBACK_SCRIPT.setLocation(new ClassPathResource("lua/seckill_rollback.lua"));
        ROLLBACK_SCRIPT.setResultType(Long.class);
    }

    private final SeckillVoucherRepository seckillVoucherRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisIdWorker redisIdWorker;
    private final OrderCreateProducer orderCreateProducer;

    public SeckillOrderResponse createSeckillOrder(Long voucherId) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        SeckillVoucher voucher = loadAndValidateVoucher(voucherId);
        executeReservation(voucherId, userId);

        long orderId = redisIdWorker.nextId("voucher-order");
        OrderCreateMessage message = new OrderCreateMessage(orderId, userId, voucherId, LocalDateTime.now());
        try {
            orderCreateProducer.sendOrderCreateMessage(message);
        } catch (RuntimeException e) {
            rollbackReservation(voucherId, userId);
            throw new BizException(ErrorCode.SYSTEM_ERROR, "秒杀请求受理失败");
        }

        return new SeckillOrderResponse(orderId, "下单请求已受理，正在排队创建订单");
    }

    public void replayDeadLetterOrder(Long voucherId, Long userId, Long orderId) {
        loadAndValidateVoucher(voucherId);
        executeReservation(voucherId, userId);
        OrderCreateMessage message = new OrderCreateMessage(orderId, userId, voucherId, LocalDateTime.now());
        try {
            orderCreateProducer.sendOrderCreateMessage(message);
        } catch (RuntimeException e) {
            rollbackReservation(voucherId, userId);
            throw new BizException(ErrorCode.DEAD_LETTER_REPLAY_FAILED, "死信重放失败");
        }
    }

    public void rollbackReservation(Long voucherId, Long userId) {
        stringRedisTemplate.execute(
                ROLLBACK_SCRIPT,
                List.of(RedisKeys.SECKILL_STOCK_PREFIX + voucherId, RedisKeys.SECKILL_ORDER_PREFIX + voucherId),
                userId.toString()
        );
    }

    private SeckillVoucher loadAndValidateVoucher(Long voucherId) {
        SeckillVoucher voucher = seckillVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "秒杀券不存在"));
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(voucher.getBeginTime())) {
            throw new BizException(ErrorCode.SECKILL_NOT_STARTED, "秒杀尚未开始");
        }
        if (now.isAfter(voucher.getEndTime())) {
            throw new BizException(ErrorCode.SECKILL_ENDED, "秒杀已结束");
        }
        return voucher;
    }

    private void executeReservation(Long voucherId, Long userId) {
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                List.of(RedisKeys.SECKILL_STOCK_PREFIX + voucherId, RedisKeys.SECKILL_ORDER_PREFIX + voucherId),
                userId.toString()
        );

        long luaResult = result == null ? -1L : result;
        if (luaResult == 1L) {
            throw new BizException(ErrorCode.SECKILL_STOCK_NOT_ENOUGH, "库存不足");
        }
        if (luaResult == 2L) {
            throw new BizException(ErrorCode.REPEAT_ORDER, "同一用户只能购买一次");
        }
        if (luaResult == 3L) {
            throw new BizException(ErrorCode.BIZ_ERROR, "秒杀库存未初始化");
        }
        if (luaResult != 0L) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "秒杀执行失败");
        }
    }
}