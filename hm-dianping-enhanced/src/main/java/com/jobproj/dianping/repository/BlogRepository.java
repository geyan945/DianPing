package com.jobproj.dianping.repository;

import com.jobproj.dianping.entity.Blog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlogRepository extends JpaRepository<Blog, Long> {
}