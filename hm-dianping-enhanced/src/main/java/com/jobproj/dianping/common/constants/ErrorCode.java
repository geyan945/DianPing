package com.jobproj.dianping.common.constants;

public final class ErrorCode {
    private ErrorCode() {
    }

    public static final int PARAM_ERROR = 4001;
    public static final int UNAUTHORIZED = 4002;
    public static final int NOT_FOUND = 4004;
    public static final int BIZ_ERROR = 4005;
    public static final int SECKILL_STOCK_NOT_ENOUGH = 4101;
    public static final int REPEAT_ORDER = 4102;
    public static final int SECKILL_NOT_STARTED = 4103;
    public static final int SECKILL_ENDED = 4104;
    public static final int DEAD_LETTER_NOT_FOUND = 4201;
    public static final int DEAD_LETTER_REPLAY_FAILED = 4202;
    public static final int SYSTEM_ERROR = 5000;
}