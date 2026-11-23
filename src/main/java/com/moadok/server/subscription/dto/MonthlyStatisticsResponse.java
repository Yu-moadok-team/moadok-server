package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.Category;
import java.math.BigDecimal;
import java.util.List;

public record MonthlyStatisticsResponse(
        String yearMonth,
        long totalAmount,
        BigDecimal changeRate,
        List<CategoryBreakdown> categories) {

    public record CategoryBreakdown(Category category, long amount, long count,
                                    BigDecimal amountRatio, BigDecimal countRatio) {}
}
