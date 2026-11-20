package com.moadok.server.subscription.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SubscriptionBatchRequest(

        // 에러 필드명이 subscriptions[1].amount 형식으로 나오려면 @Valid가 필요
        @NotEmpty(message = "1개 이상 선택해야 합니다")
        List<@NotNull(message = "항목이 비어 있습니다") @Valid SubscriptionBatchItemRequest> subscriptions
) {
}