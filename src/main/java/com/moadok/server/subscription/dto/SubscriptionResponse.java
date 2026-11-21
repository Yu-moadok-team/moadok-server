package com.moadok.server.subscription.dto;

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
        LocalDateTime createdAt
) {

    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
                s.getId(),
                s.getServiceName(),
                s.getIconUrl(),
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
                s.getCreatedAt()
        );
    }
}