package com.jobproj.dianping.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobproj.dianping.dto.RedisData;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class CacheClient {
    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(4);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public void set(String key, Object value, Duration ttl) {
        try {
            stringRedisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("serialize cache value failed", e);
        }
    }

    public void setWithRandomTtl(String key, Object value, Duration ttl, Duration maxJitter) {
        long maxJitterSeconds = maxJitter == null ? 0 : Math.max(maxJitter.getSeconds(), 0);
        long extraSeconds = maxJitterSeconds == 0 ? 0 : ThreadLocalRandom.current().nextLong(maxJitterSeconds + 1);
        set(key, value, ttl.plusSeconds(extraSeconds));
    }

    public void setWithLogicalExpire(String key, Object value, Duration ttl) {
        try {
            RedisData<Object> redisData = new RedisData<>(LocalDateTime.now().plusSeconds(ttl.getSeconds()), value);
            stringRedisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(redisData));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("serialize logical expire cache failed", e);
        }
    }

    public <R, ID> R queryWithPassThrough(String keyPrefix, String nullPrefix, ID id, Class<R> type,
                                          Function<ID, R> dbFallback, Duration ttl, Duration nullTtl,
                                          Duration randomTtlJitter) {
        String key = keyPrefix + id;
        String cached = stringRedisTemplate.opsForValue().get(key);
        if (StringUtils.hasText(cached)) {
            return deserialize(cached, type);
        }
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(nullPrefix + id))) {
            return null;
        }
        R data = dbFallback.apply(id);
        if (data == null) {
            stringRedisTemplate.opsForValue().set(nullPrefix + id, "1", nullTtl);
            return null;
        }
        setWithRandomTtl(key, data, ttl, randomTtlJitter);
        return data;
    }

    public <R, ID> R queryWithMutex(String keyPrefix, String nullPrefix, String lockPrefix, ID id, Class<R> type,
                                    Function<ID, R> dbFallback, Duration ttl, Duration nullTtl, Duration lockTtl,
                                    Duration randomTtlJitter) {
        String key = keyPrefix + id;
        String cached = stringRedisTemplate.opsForValue().get(key);
        if (StringUtils.hasText(cached)) {
            return deserialize(cached, type);
        }
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(nullPrefix + id))) {
            return null;
        }

        String lockKey = lockPrefix + id;
        boolean locked = tryLock(lockKey, lockTtl);
        if (!locked) {
            sleepQuietly(50);
            return queryWithMutex(keyPrefix, nullPrefix, lockPrefix, id, type, dbFallback, ttl, nullTtl, lockTtl, randomTtlJitter);
        }
        try {
            R data = dbFallback.apply(id);
            if (data == null) {
                stringRedisTemplate.opsForValue().set(nullPrefix + id, "1", nullTtl);
                return null;
            }
            setWithRandomTtl(key, data, ttl, randomTtlJitter);
            return data;
        } finally {
            unlock(lockKey);
        }
    }

    public <R, ID> R queryWithLogicalExpire(String keyPrefix, String lockPrefix, ID id, Class<R> type,
                                            Function<ID, R> dbFallback, Duration ttl, Duration lockTtl) {
        String key = keyPrefix + id;
        String cached = stringRedisTemplate.opsForValue().get(key);
        if (!StringUtils.hasText(cached)) {
            R data = dbFallback.apply(id);
            if (data != null) {
                setWithLogicalExpire(key, data, ttl);
            }
            return data;
        }

        RedisData<?> redisData = deserialize(cached, RedisData.class);
        R data = objectMapper.convertValue(redisData.getData(), type);
        LocalDateTime expireTime = objectMapper.convertValue(redisData.getExpireTime(), LocalDateTime.class);
        if (expireTime != null && expireTime.isAfter(LocalDateTime.now())) {
            return data;
        }

        String lockKey = lockPrefix + id;
        if (tryLock(lockKey, lockTtl)) {
            CACHE_REBUILD_EXECUTOR.submit(() -> {
                try {
                    R fresh = dbFallback.apply(id);
                    if (fresh != null) {
                        setWithLogicalExpire(key, fresh, ttl);
                    } else {
                        stringRedisTemplate.delete(key);
                    }
                } finally {
                    unlock(lockKey);
                }
            });
        }
        return data;
    }

    public void delete(String key) {
        stringRedisTemplate.delete(key);
    }

    private boolean tryLock(String key, Duration ttl) {
        Boolean success = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", ttl);
        return Boolean.TRUE.equals(success);
    }

    private void unlock(String key) {
        stringRedisTemplate.delete(key);
    }

    private <T> T deserialize(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("deserialize cache value failed", e);
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
