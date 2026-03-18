package com.jobproj.dianping.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateBlogRequest {

    @NotBlank
    private String title;

    @NotBlank
    private String content;
}