package com.jobproj.dianping.common.util;

import com.jobproj.dianping.common.constants.RedisKeys;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisIdWorker {

    private static final long BEGIN_TIMESTAMP = 1704067200L;
    private static final int COUNT_BITS = 32;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy:MM:dd");

    private final StringRedisTemplate stringRedisTemplate;

    public long nextId(String keyPrefix) {
        LocalDateTime now = LocalDateTime.now();
        long timestamp = now.toEpochSecond(ZoneOffset.UTC) - BEGIN_TIMESTAMP;
        String dateKey = now.format(DATE_FORMATTER);
        Long count = stringRedisTemplate.opsForValue()
                .increment(RedisKeys.ORDER_ID_PREFIX + keyPrefix + ":" + dateKey);
        long sequence = count == null ? 1L : count;
        return (timestamp << COUNT_BITS) | sequence;
    }
}