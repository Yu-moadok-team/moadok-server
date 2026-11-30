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

    // 기존 데이터는 최초 갱신 시 현재 결제일을 기준으로 삼습니다.
    private Integer billingDay;

    @Column(length = 30)
    private String paymentMethod;

    private LocalDate startDate;

    // 무료 체험 종료일(= 첫 결제일). 다음 결제일이 이 날짜 이후로 넘어가면 체험이 끝난 것
    private LocalDate trialEndDate;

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
                         String memo, SubscriptionSource source, LocalDate trialEndDate) {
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
        this.trialEndDate = trialEndDate;
    }

    public void updateDetails(Subscription details) {
        serviceName = details.serviceName;
        iconUrl = details.iconUrl;
        currency = details.currency;
        amount = details.amount;
        if (billingCycle != details.billingCycle || !nextPaymentDate.equals(details.nextPaymentDate)) {
            billingDay = null;
        }
        billingCycle = details.billingCycle;
        nextPaymentDate = details.nextPaymentDate;
        paymentMethod = details.paymentMethod;
        startDate = details.startDate;
        category = details.category;
        memo = details.memo;
        trialEndDate = details.trialEndDate;
    }

    public void cancel(LocalDate date) {
        if (status == SubscriptionStatus.ACTIVE) {
            status = SubscriptionStatus.CANCELED;
            canceledDate = date;
        }
    }

    public void advancePaymentDate() {
        if (billingDay == null) {
            billingDay = nextPaymentDate.getDayOfMonth();
        }
        nextPaymentDate = followingPaymentDate(nextPaymentDate);
    }

    public LocalDate followingPaymentDate(LocalDate date) {
        return billingCycle.advance(date, billingDay == null
                ? nextPaymentDate.getDayOfMonth() : billingDay);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0);
    }
}