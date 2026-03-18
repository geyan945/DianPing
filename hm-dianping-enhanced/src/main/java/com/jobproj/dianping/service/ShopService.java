package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.entity.Shop;
import com.jobproj.dianping.repository.ShopRepository;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final ShopRepository shopRepository;
    private final CacheClient cacheClient;
    private final ElasticsearchShopService elasticsearchShopService;

    @Value("${hm.cache.shop-ttl-minutes}")
    private long shopTtlMinutes;

    @Value("${hm.cache.shop-random-ttl-max-minutes:5}")
    private long shopRandomTtlMaxMinutes;

    @Value("${hm.cache.shop-logical-expire-minutes:30}")
    private long shopLogicalExpireMinutes;

    @Value("${hm.cache.null-ttl-minutes}")
    private long nullTtlMinutes;

    @Value("${hm.cache.lock-ttl-seconds}")
    private long lockTtlSeconds;

    @Value("${hm.cache.hot-shop-ids:}")
    private String hotShopIds;

    public Shop getShopByIdAuto(Long id) {
        return isHotShop(id) ? getShopByIdWithLogicalExpire(id) : getShopById(id);
    }

    public Shop getShopById(Long id) {
        Shop shop = cacheClient.queryWithPassThrough(
                RedisKeys.SHOP_CACHE_PREFIX,
                RedisKeys.SHOP_NULL_PREFIX,
                id,
                Shop.class,
                this::findShopOrNull,
                Duration.ofMinutes(shopTtlMinutes),
                Duration.ofMinutes(nullTtlMinutes),
                Duration.ofMinutes(shopRandomTtlMaxMinutes)
        );
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商铺不存在");
        }
        return shop;
    }

    public Shop getShopByIdWithMutex(Long id) {
        Shop shop = cacheClient.queryWithMutex(
                RedisKeys.SHOP_CACHE_PREFIX,
                RedisKeys.SHOP_NULL_PREFIX,
                RedisKeys.SHOP_LOCK_PREFIX,
                id,
                Shop.class,
                this::findShopOrNull,
                Duration.ofMinutes(shopTtlMinutes),
                Duration.ofMinutes(nullTtlMinutes),
                Duration.ofSeconds(lockTtlSeconds),
                Duration.ofMinutes(shopRandomTtlMaxMinutes)
        );
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商铺不存在");
        }
        return shop;
    }

    public Shop getShopByIdWithLogicalExpire(Long id) {
        Shop shop = cacheClient.queryWithLogicalExpire(
                RedisKeys.SHOP_CACHE_PREFIX,
                RedisKeys.SHOP_LOCK_PREFIX,
                id,
                Shop.class,
                this::findShopOrNull,
                Duration.ofMinutes(shopLogicalExpireMinutes),
                Duration.ofSeconds(lockTtlSeconds)
        );
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商铺不存在");
        }
        return shop;
    }

    public List<Shop> searchShops(String keyword, int size) {
        return elasticsearchShopService.search(keyword, size);
    }

    public int reindexAllShops() {
        return elasticsearchShopService.reindexAllShops();
    }

    @Transactional
    public Shop saveShop(Shop shop) {
        Shop saved = shopRepository.save(shop);
        rebuildShopCache(saved.getId());
        elasticsearchShopService.syncShop(saved);
        return saved;
    }

    @Transactional
    public Shop updateShop(Long id, Shop request) {
        Shop existing = shopRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "商铺不存在"));
        existing.setName(request.getName());
        existing.setTypeId(request.getTypeId());
        existing.setAddress(request.getAddress());
        Shop updated = shopRepository.save(existing);
        evictShopCache(id);
        if (isHotShop(id)) {
            rebuildShopCache(id);
        }
        elasticsearchShopService.syncShop(updated);
        return updated;
    }

    public Shop preheatShopCache(Long id) {
        Shop shop = shopRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "商铺不存在"));
        rebuildShopCache(id);
        elasticsearchShopService.syncShop(shop);
        return shop;
    }

    public void evictShopCache(Long id) {
        cacheClient.delete(RedisKeys.SHOP_CACHE_PREFIX + id);
        cacheClient.delete(RedisKeys.SHOP_NULL_PREFIX + id);
    }

    private void rebuildShopCache(Long id) {
        Shop shop = findShopOrNull(id);
        if (shop == null) {
            evictShopCache(id);
            return;
        }
        if (isHotShop(id)) {
            cacheClient.setWithLogicalExpire(
                    RedisKeys.SHOP_CACHE_PREFIX + id,
                    shop,
                    Duration.ofMinutes(shopLogicalExpireMinutes)
            );
            cacheClient.delete(RedisKeys.SHOP_NULL_PREFIX + id);
            return;
        }
        cacheClient.setWithRandomTtl(
                RedisKeys.SHOP_CACHE_PREFIX + id,
                shop,
                Duration.ofMinutes(shopTtlMinutes),
                Duration.ofMinutes(shopRandomTtlMaxMinutes)
        );
        cacheClient.delete(RedisKeys.SHOP_NULL_PREFIX + id);
    }

    private Shop findShopOrNull(Long id) {
        return shopRepository.findById(id).orElse(null);
    }

    private boolean isHotShop(Long id) {
        if (!StringUtils.hasText(hotShopIds)) {
            return false;
        }
        Set<Long> hotIds = Arrays.stream(hotShopIds.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(Long::valueOf)
                .collect(Collectors.toSet());
        return hotIds.contains(id);
    }
}