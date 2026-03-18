package com.jobproj.dianping.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class SendCodeRequest {
    @NotBlank
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式错误")
    private String phone;
}
