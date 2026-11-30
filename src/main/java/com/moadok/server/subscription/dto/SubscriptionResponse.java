package com.moadok.server.subscription.dto;

import com.moadok.server.image.KnownServiceIcons;
import com.moadok.server.subscription.domain.BillingCycle;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionSource;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record SubscriptionResponse(
        Long id,
        String serviceName,
        String iconUrl,
        String currency,
        Long amount,
        BillingCycle billingCycle,
        LocalDate nextPaymentDate,
        String paymentMethod,
        LocalDate startDate,
        Category category,
        String memo,
        SubscriptionStatus status,
        LocalDate canceledDate,
        SubscriptionSource source,
        LocalDateTime createdAt,
        LocalDate trialEndDate
) {

    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
                s.getId(),
                s.getServiceName(),
                // FN-23: 아이콘을 고르지 않은 지원 서비스는 확인된 기본 아이콘으로 표시
                s.getIconUrl() != null ? s.getIconUrl() : KnownServiceIcons.urlFor(s.getServiceName()),
                s.getCurrency(),
                s.getAmount(),
                s.getBillingCycle(),
                s.getNextPaymentDate(),
                s.getPaymentMethod(),
                s.getStartDate(),
                s.getCategory(),
                s.getMemo(),
                s.getStatus(),
                s.getCanceledDate(),
                s.getSource(),
                s.getCreatedAt(),
                s.getTrialEndDate()
        );
    }
}