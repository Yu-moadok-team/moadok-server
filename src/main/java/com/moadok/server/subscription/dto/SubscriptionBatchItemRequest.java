package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.BillingCycle;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;
import java.time.LocalDate;
import java.util.List;

// 일괄 저장 항목  시작일,메모는 자동 등록 단계에서 받지 않음
// 결제 수단과 지난 결제 내역은 메일에서 찾은 경우에만 옴 (없으면 null / 빈 목록)
public record SubscriptionBatchItemRequest(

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

        Category category,

        @Size(max = 30, message = "결제 수단은 30자 이하여야 합니다")
        String paymentMethod,

        // 메일로 확인한 지난 결제. 등록일 이전 지출이 월별 통계에 들어가도록 결제 내역으로 저장
        @Size(max = 24, message = "지난 결제 내역이 너무 많습니다")
        List<@NotNull @Valid PastPayment> pastPayments
) {

    public record PastPayment(
            @NotNull(message = "필수 항목입니다")
            @PastOrPresent(message = "지난 결제일은 오늘 이전이어야 합니다")
            LocalDate paymentDate,

            @NotNull(message = "필수 항목입니다")
            @Positive(message = "금액은 1 이상이어야 합니다")
            Long amount
    ) {
    }

    public List<PastPayment> pastPaymentsOrEmpty() {
        return pastPayments == null ? List.of() : pastPayments;
    }


    // 자동 등록 항목을 엔티티로 변환. source는 항상 GMAIL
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
                .category(category)
                .source(SubscriptionSource.GMAIL)
                .build();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}