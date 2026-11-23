package com.moadok.server.subscription.service;

import com.moadok.server.auth.CurrentUser;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Payment;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse.CategoryBreakdown;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MonthlyStatisticsService {
    private final SubscriptionRepository subscriptions;
    private final PaymentRepository payments;

    public MonthlyStatisticsResponse calculate(YearMonth month) {
        Long userId = CurrentUser.id();
        YearMonth previousMonth = month.minusMonths(1);
        LocalDate start = previousMonth.atDay(1);
        LocalDate end = month.plusMonths(1).atDay(1);
        LocalDate monthStart = month.atDay(1);

        List<Subscription> active = subscriptions.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                userId, SubscriptionStatus.ACTIVE);
        Set<Long> activeIds = new HashSet<>();
        Map<Category, Long> counts = new EnumMap<>(Category.class);
        for (Subscription subscription : active) {
            activeIds.add(subscription.getId());
            counts.merge(subscription.getCategory(), 1L, Long::sum);
        }

        long total = 0;
        long previous = 0;
        Map<Category, Long> amounts = new EnumMap<>(Category.class);
        Set<Occurrence> recorded = new HashSet<>();
        for (Payment payment : payments.findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                userId, start, end)) {
            Long id = payment.getSubscription().getId();
            LocalDate date = payment.getPaymentDate();
            recorded.add(new Occurrence(id, date));
            if (date.isBefore(monthStart)) {
                previous += payment.getAmount();
            } else {
                total += payment.getAmount();
                if (activeIds.contains(id)) {
                    amounts.merge(payment.getCategory(), payment.getAmount(), Long::sum);
                }
            }
        }

        for (Subscription subscription : active) {
            for (LocalDate date = subscription.getNextPaymentDate(); date.isBefore(end);
                    date = subscription.followingPaymentDate(date)) {
                if (date.isBefore(start) || recorded.contains(new Occurrence(subscription.getId(), date))) {
                    continue;
                }
                if (date.isBefore(monthStart)) {
                    previous += subscription.getAmount();
                } else {
                    total += subscription.getAmount();
                    amounts.merge(subscription.getCategory(), subscription.getAmount(), Long::sum);
                }
            }
        }

        long categoryTotal = amounts.values().stream().mapToLong(Long::longValue).sum();
        List<CategoryBreakdown> categories = new ArrayList<>();
        for (Category category : Category.values()) {
            long amount = amounts.getOrDefault(category, 0L);
            long count = counts.getOrDefault(category, 0L);
            categories.add(new CategoryBreakdown(category, amount, count,
                    ratio(amount, categoryTotal), ratio(count, active.size())));
        }

        BigDecimal changeRate = previous == 0 ? null : ratio(total - previous, previous);
        return new MonthlyStatisticsResponse(month.toString(), total, changeRate, List.copyOf(categories));
    }

    private static BigDecimal ratio(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator).movePointRight(2)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private record Occurrence(Long subscriptionId, LocalDate date) {}
}
