package com.jobproj.dianping.mq;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderCreateMessage {
    private Long orderId;
    private Long userId;
    private Long voucherId;
    private LocalDateTime requestTime;
}