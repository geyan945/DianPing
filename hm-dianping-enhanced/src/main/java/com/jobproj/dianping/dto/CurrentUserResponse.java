package com.jobproj.dianping.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CurrentUserResponse {
    private Long userId;
    private String phone;
    private String nickName;
}
