package com.jobproj.dianping.common.constants;

public final class RedisKeys {
    private RedisKeys() {
    }

    public static final String LOGIN_TOKEN_PREFIX = "dp:login:token:";
    public static final String LOGIN_CODE_PREFIX = "dp:login:code:";
    public static final String SHOP_CACHE_PREFIX = "dp:cache:shop:";
    public static final String SHOP_NULL_PREFIX = "dp:cache:shop:null:";
    public static final String SHOP_LOCK_PREFIX = "dp:lock:shop:";
    public static final String SECKILL_STOCK_PREFIX = "dp:seckill:stock:";
    public static final String SECKILL_ORDER_PREFIX = "dp:seckill:order:";
    public static final String ORDER_DEDUP_PREFIX = "dp:order:dedup:";
    public static final String ORDER_ID_PREFIX = "dp:icr:order:";
    public static final String FEED_PREFIX = "dp:feed:";
}