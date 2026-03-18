package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.entity.VoucherOrder;
import com.jobproj.dianping.mq.OrderCreateMessage;
import com.jobproj.dianping.repository.SeckillVoucherRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoucherOrderService {

    private final SeckillVoucherRepository seckillVoucherRepository;
    private final EntityManager entityManager;

    @Transactional
    public void createVoucherOrder(OrderCreateMessage message) {
        VoucherOrder order = new VoucherOrder();
        order.setId(message.getOrderId());
        order.setUserId(message.getUserId());
        order.setVoucherId(message.getVoucherId());
        order.setStatus(1);
        entityManager.persist(order);

        int updated = seckillVoucherRepository.decrementStockIfAvailable(message.getVoucherId());
        if (updated <= 0) {
            throw new BizException(ErrorCode.SECKILL_STOCK_NOT_ENOUGH, "库存不足");
        }
    }
}