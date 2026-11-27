package com.moadok.server.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "subscription_payments", uniqueConstraints =
        @UniqueConstraint(columnNames = {"subscription_id", "payment_date"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category;

    public Payment(Subscription subscription) {
        this.subscription = subscription;
        this.paymentDate = subscription.getNextPaymentDate();
        this.amount = subscription.getAmount();
        this.category = subscription.getCategory();
    }

    // 메일 자동 등록 시 이미 결제된 내역 (결제일·금액은 메일 기준)
    public Payment(Subscription subscription, LocalDate paymentDate, long amount) {
        this.subscription = subscription;
        this.paymentDate = paymentDate;
        this.amount = amount;
        this.category = subscription.getCategory();
    }
}
