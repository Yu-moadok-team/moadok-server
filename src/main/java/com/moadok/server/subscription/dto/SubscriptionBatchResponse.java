package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.Subscription;
import java.util.List;

public record SubscriptionBatchResponse(
        int savedCount,
        List<SubscriptionResponse> subscriptions
) {

    public static SubscriptionBatchResponse from(List<Subscription> saved) {
        List<SubscriptionResponse> responses = saved.stream()
                .map(SubscriptionResponse::from)
                .toList();
        return new SubscriptionBatchResponse(responses.size(), responses);
    }
}