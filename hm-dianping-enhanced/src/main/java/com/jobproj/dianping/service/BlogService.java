package com.jobproj.dianping.service;

import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.common.util.RedisIdWorker;
import com.jobproj.dianping.common.util.UserContext;
import com.jobproj.dianping.dto.BlogResponse;
import com.jobproj.dianping.dto.CreateBlogRequest;
import com.jobproj.dianping.dto.FeedQueryResponse;
import com.jobproj.dianping.entity.Blog;
import com.jobproj.dianping.entity.Follow;
import com.jobproj.dianping.repository.BlogRepository;
import com.jobproj.dianping.repository.FollowRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BlogService {

    private static final int FEED_PAGE_SIZE = 10;

    private final BlogRepository blogRepository;
    private final FollowRepository followRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisIdWorker redisIdWorker;
    private final EntityManager entityManager;

    @Transactional
    public BlogResponse publish(CreateBlogRequest request) {
        Long userId = requireUserId();

        Blog blog = new Blog();
        blog.setId(redisIdWorker.nextId("blog"));
        blog.setUserId(userId);
        blog.setTitle(request.getTitle());
        blog.setContent(request.getContent());
        blog.setLiked(0);
        entityManager.persist(blog);
        entityManager.flush();

        long score = blog.getCreateTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        List<Follow> followers = followRepository.findByFollowUserId(userId);
        for (Follow follower : followers) {
            stringRedisTemplate.opsForZSet().add(RedisKeys.FEED_PREFIX + follower.getUserId(), blog.getId().toString(), score);
        }

        return toResponse(blog);
    }

    public FeedQueryResponse queryFeed(Long maxTime, Integer offset) {
        Long userId = requireUserId();
        long maxScore = maxTime == null || maxTime <= 0 ? Long.MAX_VALUE : maxTime;
        int currentOffset = offset == null || offset < 0 ? 0 : offset;

        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .reverseRangeByScoreWithScores(RedisKeys.FEED_PREFIX + userId, 0, maxScore, currentOffset, FEED_PAGE_SIZE);
        if (tuples == null || tuples.isEmpty()) {
            return new FeedQueryResponse(List.of(), 0L, 0);
        }

        List<Long> blogIds = new ArrayList<>();
        long minTime = 0L;
        int nextOffset = 0;
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            if (tuple.getValue() == null || tuple.getScore() == null) {
                continue;
            }
            long score = tuple.getScore().longValue();
            blogIds.add(Long.valueOf(tuple.getValue()));
            if (minTime == 0L || score < minTime) {
                minTime = score;
                nextOffset = 1;
            } else if (score == minTime) {
                nextOffset++;
            }
        }

        List<Blog> blogs = blogRepository.findAllById(blogIds);
        Map<Long, Blog> blogMap = new HashMap<>();
        for (Blog blog : blogs) {
            blogMap.put(blog.getId(), blog);
        }
        List<BlogResponse> items = blogIds.stream()
                .map(blogMap::get)
                .filter(java.util.Objects::nonNull)
                .map(this::toResponse)
                .collect(Collectors.toList());

        return new FeedQueryResponse(items, minTime, nextOffset);
    }

    private BlogResponse toResponse(Blog blog) {
        return new BlogResponse(blog.getId(), blog.getUserId(), blog.getTitle(), blog.getContent(), blog.getLiked(), blog.getCreateTime());
    }

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        return userId;
    }
}