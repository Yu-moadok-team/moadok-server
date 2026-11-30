package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.BillingCycle;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionSource;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SubscriptionCreateRequest(

        @NotBlank(message = "필수 항목입니다")
        @Size(max = 30, message = "서비스명은 30자 이하여야 합니다")
        String serviceName,

        @Size(max = 500, message = "아이콘 주소가 너무 깁니다")
        String iconUrl,

        @Size(max = 3, message = "통화 코드는 3자여야 합니다")
        String currency,

        @NotNull(message = "필수 항목입니다")
        @Positive(message = "금액은 1 이상이어야 합니다")
        Long amount,

        @NotNull(message = "필수 항목입니다")
        BillingCycle billingCycle,

        @NotNull(message = "필수 항목입니다")
        @FutureOrPresent(message = "다음 결제일은 오늘 이후여야 합니다")
        LocalDate nextPaymentDate,

        @Size(max = 30, message = "결제 수단은 30자 이하여야 합니다")
        String paymentMethod,

        @PastOrPresent(message = "시작일은 오늘 이전이어야 합니다")
        LocalDate startDate,

        Category category,

        @Size(max = 100, message = "메모는 100자 이하여야 합니다")
        String memo,

        // 무료 체험 중이면 종료일(= 첫 결제일). 체험이 아니면 null
        LocalDate trialEndDate
) {

    // 수동 등록 요청을 엔티티로 변환. 선택 문자열의 ""는 null로 저장
    public Subscription toEntity(Long userId) {
        return Subscription.builder()
                .userId(userId)
                .serviceName(serviceName.trim())
                .iconUrl(blankToNull(iconUrl))
                .currency(blankToNull(currency))
                .amount(amount)
                .billingCycle(billingCycle)
                .nextPaymentDate(nextPaymentDate)
                .paymentMethod(blankToNull(paymentMethod))
                .startDate(startDate)
                .category(category)
                .memo(blankToNull(memo))
                .source(SubscriptionSource.MANUAL)
                .trialEndDate(trialEndDate)
                .build();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}