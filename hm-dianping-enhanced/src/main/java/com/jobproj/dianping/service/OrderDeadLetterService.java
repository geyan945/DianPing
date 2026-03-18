package com.jobproj.dianping.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.entity.OrderDeadLetterRecord;
import com.jobproj.dianping.mq.OrderCreateMessage;
import com.jobproj.dianping.repository.OrderDeadLetterRecordRepository;
import jakarta.transaction.Transactional;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderDeadLetterService {

    private static final int STATUS_ROLLED_BACK = 1;
    private static final int STATUS_REPLAYED = 2;
    private static final int STATUS_DISCARDED = 3;

    private final OrderDeadLetterRecordRepository orderDeadLetterRecordRepository;
    private final ObjectMapper objectMapper;
    private final VoucherSeckillService voucherSeckillService;

    @Transactional
    public OrderDeadLetterRecord recordRolledBack(OrderCreateMessage message, String reason) {
        OrderDeadLetterRecord record = orderDeadLetterRecordRepository.findByOrderId(message.getOrderId())
                .orElseGet(OrderDeadLetterRecord::new);
        record.setOrderId(message.getOrderId());
        record.setUserId(message.getUserId());
        record.setVoucherId(message.getVoucherId());
        record.setStatus(STATUS_ROLLED_BACK);
        record.setReason(reason);
        record.setPayloadJson(writePayload(message));
        return orderDeadLetterRecordRepository.save(record);
    }

    public List<OrderDeadLetterRecord> listRecent() {
        return orderDeadLetterRecordRepository.findTop50ByOrderByCreateTimeDesc();
    }

    @Transactional
    public OrderDeadLetterRecord replay(Long id) {
        OrderDeadLetterRecord record = orderDeadLetterRecordRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.DEAD_LETTER_NOT_FOUND, "死信记录不存在"));
        if (record.getStatus() != STATUS_ROLLED_BACK) {
            throw new BizException(ErrorCode.DEAD_LETTER_REPLAY_FAILED, "当前死信状态不允许重放");
        }
        voucherSeckillService.replayDeadLetterOrder(record.getVoucherId(), record.getUserId(), record.getOrderId());
        record.setStatus(STATUS_REPLAYED);
        record.setReason("dead letter replayed manually");
        return orderDeadLetterRecordRepository.save(record);
    }

    @Transactional
    public OrderDeadLetterRecord discard(Long id) {
        OrderDeadLetterRecord record = orderDeadLetterRecordRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.DEAD_LETTER_NOT_FOUND, "死信记录不存在"));
        record.setStatus(STATUS_DISCARDED);
        record.setReason("dead letter discarded manually");
        return orderDeadLetterRecordRepository.save(record);
    }

    private String writePayload(OrderCreateMessage message) {
        try {
            return objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}