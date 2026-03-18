package com.jobproj.dianping.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tb_voucher_order", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_voucher", columnNames = {"user_id", "voucher_id"})
})
public class VoucherOrder {

    @Id
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "voucher_id", nullable = false)
    private Long voucherId;

    @Column(nullable = false)
    private Integer status;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (this.status == null) {
            this.status = 1;
        }
        if (this.createTime == null) {
            this.createTime = LocalDateTime.now();
        }
    }
}