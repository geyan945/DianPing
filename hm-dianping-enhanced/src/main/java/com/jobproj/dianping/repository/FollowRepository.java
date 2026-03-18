package com.jobproj.dianping.repository;

import com.jobproj.dianping.entity.Follow;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    boolean existsByUserIdAndFollowUserId(Long userId, Long followUserId);

    void deleteByUserIdAndFollowUserId(Long userId, Long followUserId);

    List<Follow> findByFollowUserId(Long followUserId);
}