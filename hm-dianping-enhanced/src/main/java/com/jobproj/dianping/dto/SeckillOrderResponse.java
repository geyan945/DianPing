package com.jobproj.dianping.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SeckillOrderResponse {
    private Long orderId;
    private String status;
}