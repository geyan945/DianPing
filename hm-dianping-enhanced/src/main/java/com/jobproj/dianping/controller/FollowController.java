package com.jobproj.dianping.controller;

import com.jobproj.dianping.common.api.ApiResponse;
import com.jobproj.dianping.service.FollowService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/follow")
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    @PostMapping("/{followUserId}")
    public ApiResponse<Map<String, Object>> follow(@PathVariable Long followUserId) {
        return ApiResponse.ok(followService.follow(followUserId));
    }

    @DeleteMapping("/{followUserId}")
    public ApiResponse<Map<String, Object>> unfollow(@PathVariable Long followUserId) {
        return ApiResponse.ok(followService.unfollow(followUserId));
    }
}