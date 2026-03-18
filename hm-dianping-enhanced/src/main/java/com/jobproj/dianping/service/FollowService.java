package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.util.UserContext;
import com.jobproj.dianping.entity.Follow;
import com.jobproj.dianping.repository.FollowRepository;
import com.jobproj.dianping.repository.UserRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;

    @Transactional
    public Map<String, Object> follow(Long followUserId) {
        Long userId = requireUserId();
        if (userId.equals(followUserId)) {
            throw new BizException(ErrorCode.BIZ_ERROR, "不能关注自己");
        }
        if (!userRepository.existsById(followUserId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "被关注用户不存在");
        }
        if (followRepository.existsByUserIdAndFollowUserId(userId, followUserId)) {
            return Map.of("followed", true, "alreadyFollowed", true);
        }
        Follow follow = new Follow();
        follow.setUserId(userId);
        follow.setFollowUserId(followUserId);
        followRepository.save(follow);
        return Map.of("followed", true, "alreadyFollowed", false);
    }

    @Transactional
    public Map<String, Object> unfollow(Long followUserId) {
        Long userId = requireUserId();
        followRepository.deleteByUserIdAndFollowUserId(userId, followUserId);
        return Map.of("followed", false);
    }

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        return userId;
    }
}