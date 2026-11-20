package com.moadok.server.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "subscriptions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 소유자. 인증(JWT) 구현 전까지는 임시 값을 사용
    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 30)
    private String serviceName;

    @Column(length = 500)
    private String iconUrl;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private Long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingCycle billingCycle;

    @Column(nullable = false)
    private LocalDate nextPaymentDate;

    @Column(length = 30)
    private String paymentMethod;

    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(length = 100)
    private String memo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    private LocalDate canceledDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionSource source;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private Subscription(Long userId, String serviceName, String iconUrl, String currency,
                         Long amount, BillingCycle billingCycle, LocalDate nextPaymentDate,
                         String paymentMethod, LocalDate startDate, Category category,
                         String memo, SubscriptionSource source) {
        this.userId = userId;
        this.serviceName = serviceName;
        this.iconUrl = iconUrl;
        this.currency = (currency == null) ? "KRW" : currency;
        this.amount = amount;
        this.billingCycle = billingCycle;
        this.nextPaymentDate = nextPaymentDate;
        this.paymentMethod = paymentMethod;
        this.startDate = startDate;
        this.category = (category == null) ? Category.ETC : category;
        this.memo = memo;
        this.status = SubscriptionStatus.ACTIVE;
        this.canceledDate = null;
        this.source = source;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0);
    }
}