package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.common.util.RedisIdWorker;
import com.jobproj.dianping.dto.CreateSeckillVoucherRequest;
import com.jobproj.dianping.entity.SeckillVoucher;
import com.jobproj.dianping.entity.Voucher;
import com.jobproj.dianping.repository.SeckillVoucherRepository;
import com.jobproj.dianping.repository.ShopRepository;
import com.jobproj.dianping.repository.VoucherRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository voucherRepository;
    private final SeckillVoucherRepository seckillVoucherRepository;
    private final ShopRepository shopRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisIdWorker redisIdWorker;

    @Transactional
    public Map<String, Object> createSeckillVoucher(CreateSeckillVoucherRequest request) {
        if (!shopRepository.existsById(request.getShopId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "商铺不存在");
        }
        if (!request.getEndTime().isAfter(request.getBeginTime())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }

        long voucherId = redisIdWorker.nextId("voucher");

        Voucher voucher = new Voucher();
        voucher.setId(voucherId);
        voucher.setShopId(request.getShopId());
        voucher.setTitle(request.getTitle());
        voucher.setSubTitle(request.getSubTitle());
        voucher.setRules(request.getRules());
        voucher.setPayValue(request.getPayValue());
        voucher.setActualValue(request.getActualValue());
        voucher.setType(1);
        voucher.setStatus(1);
        voucherRepository.save(voucher);

        SeckillVoucher seckillVoucher = new SeckillVoucher();
        seckillVoucher.setVoucherId(voucherId);
        seckillVoucher.setStock(request.getStock());
        seckillVoucher.setBeginTime(request.getBeginTime());
        seckillVoucher.setEndTime(request.getEndTime());
        seckillVoucherRepository.save(seckillVoucher);

        initializeSeckillStock(voucherId, request.getStock());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("voucherId", voucherId);
        result.put("stock", request.getStock());
        result.put("beginTime", request.getBeginTime());
        result.put("endTime", request.getEndTime());
        return result;
    }

    public Map<String, Object> initStock(Long voucherId) {
        SeckillVoucher seckillVoucher = seckillVoucherRepository.findById(voucherId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "秒杀券不存在"));
        initializeSeckillStock(voucherId, seckillVoucher.getStock());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("voucherId", voucherId);
        result.put("stock", seckillVoucher.getStock());
        result.put("initialized", true);
        return result;
    }

    private void initializeSeckillStock(Long voucherId, Integer stock) {
        stringRedisTemplate.opsForValue().set(RedisKeys.SECKILL_STOCK_PREFIX + voucherId, String.valueOf(stock));
        stringRedisTemplate.delete(RedisKeys.SECKILL_ORDER_PREFIX + voucherId);
    }
}