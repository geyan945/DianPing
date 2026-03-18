package com.jobproj.dianping.repository;

import com.jobproj.dianping.entity.VoucherOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoucherOrderRepository extends JpaRepository<VoucherOrder, Long> {

    boolean existsByUserIdAndVoucherId(Long userId, Long voucherId);
}