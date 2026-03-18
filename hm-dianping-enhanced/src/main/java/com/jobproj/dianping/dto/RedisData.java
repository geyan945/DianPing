package com.jobproj.dianping.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RedisData<T> {
    private LocalDateTime expireTime;
    private T data;
}
