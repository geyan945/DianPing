package com.jobproj.dianping.controller;

import com.jobproj.dianping.common.api.ApiResponse;
import com.jobproj.dianping.dto.CreateSeckillVoucherRequest;
import com.jobproj.dianping.dto.SeckillOrderResponse;
import com.jobproj.dianping.entity.OrderDeadLetterRecord;
import com.jobproj.dianping.service.OrderDeadLetterService;
import com.jobproj.dianping.service.VoucherSeckillService;
import com.jobproj.dianping.service.VoucherService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/voucher")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService voucherService;
    private final VoucherSeckillService voucherSeckillService;
    private final OrderDeadLetterService orderDeadLetterService;

    @PostMapping("/seckill")
    public ApiResponse<Map<String, Object>> createSeckillVoucher(@Valid @RequestBody CreateSeckillVoucherRequest request) {
        return ApiResponse.ok(voucherService.createSeckillVoucher(request));
    }

    @PostMapping("/seckill/{voucherId}")
    public ApiResponse<SeckillOrderResponse> seckillVoucher(@PathVariable Long voucherId) {
        return ApiResponse.ok(voucherSeckillService.createSeckillOrder(voucherId));
    }

    @PostMapping("/seckill/{voucherId}/stock/init")
    public ApiResponse<Map<String, Object>> initStock(@PathVariable Long voucherId) {
        return ApiResponse.ok(voucherService.initStock(voucherId));
    }

    @GetMapping("/dead-letter")
    public ApiResponse<List<OrderDeadLetterRecord>> listDeadLetters() {
        return ApiResponse.ok(orderDeadLetterService.listRecent());
    }

    @PostMapping("/dead-letter/{id}/replay")
    public ApiResponse<OrderDeadLetterRecord> replayDeadLetter(@PathVariable Long id) {
        return ApiResponse.ok(orderDeadLetterService.replay(id));
    }

    @PostMapping("/dead-letter/{id}/discard")
    public ApiResponse<OrderDeadLetterRecord> discardDeadLetter(@PathVariable Long id) {
        return ApiResponse.ok(orderDeadLetterService.discard(id));
    }
}