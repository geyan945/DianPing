package com.jobproj.dianping.controller;

import com.jobproj.dianping.common.api.ApiResponse;
import com.jobproj.dianping.dto.BlogResponse;
import com.jobproj.dianping.dto.CreateBlogRequest;
import com.jobproj.dianping.dto.FeedQueryResponse;
import com.jobproj.dianping.service.BlogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class BlogController {

    private final BlogService blogService;

    @PostMapping("/blog")
    public ApiResponse<BlogResponse> publish(@Valid @RequestBody CreateBlogRequest request) {
        return ApiResponse.ok(blogService.publish(request));
    }

    @GetMapping("/feed")
    public ApiResponse<FeedQueryResponse> queryFeed(@RequestParam(required = false) Long maxTime,
                                                    @RequestParam(required = false) Integer offset) {
        return ApiResponse.ok(blogService.queryFeed(maxTime, offset));
    }
}