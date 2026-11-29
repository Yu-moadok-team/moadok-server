package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.Category;
import java.math.BigDecimal;
import java.util.List;

/**
 * 월 통계. 모든 금액은 원화(KRW)이며, 외화 결제는 결제 당일 환율로 환산합니다.
 *
 * @param currency           항상 "KRW"
 * @param previousAmount     전월 총지출 (원화)
 * @param converted          외화 결제를 환산한 금액이 포함됐으면 true (화면에 "환산 금액(참고용)" 표시)
 * @param unconvertedCount   환율을 구하지 못해 합계에서 빠진 결제 건수 (0이 정상)
 */
public record MonthlyStatisticsResponse(
        String yearMonth,
        String currency,
        long totalAmount,
        long previousAmount,
        BigDecimal changeRate,
        boolean converted,
        int unconvertedCount,
        List<CategoryBreakdown> categories) {

    public record CategoryBreakdown(Category category, long amount, long count,
                                    BigDecimal amountRatio, BigDecimal countRatio) {}
}
