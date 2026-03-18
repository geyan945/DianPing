package com.jobproj.dianping.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tb_voucher")
public class Voucher {

    @Id
    private Long id;

    @Column(name = "shop_id", nullable = false)
    private Long shopId;

    @Column(nullable = false, length = 128)
    private String title;

    @Column(name = "sub_title", length = 255)
    private String subTitle;

    @Column(length = 512)
    private String rules;

    @Column(name = "pay_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal payValue;

    @Column(name = "actual_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal actualValue;

    @Column(nullable = false)
    private Integer type;

    @Column(nullable = false)
    private Integer status;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "update_time", nullable = false)
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        this.createTime = now;
        this.updateTime = now;
        if (this.type == null) {
            this.type = 1;
        }
        if (this.status == null) {
            this.status = 1;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updateTime = LocalDateTime.now();
    }
}