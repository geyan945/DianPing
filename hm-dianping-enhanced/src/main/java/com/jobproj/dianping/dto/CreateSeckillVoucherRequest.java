package com.jobproj.dianping.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class CreateSeckillVoucherRequest {

    @NotNull
    private Long shopId;

    @NotBlank
    private String title;

    private String subTitle;

    private String rules;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal payValue;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal actualValue;

    @NotNull
    @Min(1)
    private Integer stock;

    @NotNull
    @Future
    private LocalDateTime beginTime;

    @NotNull
    @Future
    private LocalDateTime endTime;
}