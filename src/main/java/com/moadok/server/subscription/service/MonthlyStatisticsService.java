package com.moadok.server.subscription.service;

import com.moadok.server.auth.CurrentUser;
import com.moadok.server.exchange.ExchangeRateService;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Payment;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse.CategoryBreakdown;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse.SubscriptionBreakdown;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
    private final ExchangeRateService exchangeRates;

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

        Totals totals = new Totals();
        Map<Category, Long> amounts = new EnumMap<>(Category.class);
        Set<Occurrence> recorded = new HashSet<>();
        for (Payment payment : payments.findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                userId, start, end)) {
            Subscription subscription = payment.getSubscription();
            LocalDate date = payment.getPaymentDate();
            recorded.add(new Occurrence(subscription.getId(), date));
            Long krw = totals.krw(payment.getAmount(), subscription.getCurrency(), date);
            if (krw == null) {
                continue;
            }
            if (date.isBefore(monthStart)) {
                totals.previous += krw;
            } else {
                totals.current += krw;
                totals.add(subscription, payment.getAmount(), krw);
                if (activeIds.contains(subscription.getId())) {
                    amounts.merge(payment.getCategory(), krw, Long::sum);
                }
            }
        }

        // 아직 결제 내역이 없는 예정 결제 (오늘 이후는 최신 환율로 환산)
        for (Subscription subscription : active) {
            for (LocalDate date = subscription.getNextPaymentDate(); date.isBefore(end);
                    date = subscription.followingPaymentDate(date)) {
                if (date.isBefore(start) || recorded.contains(new Occurrence(subscription.getId(), date))) {
                    continue;
                }
                Long krw = totals.krw(subscription.getAmount(), subscription.getCurrency(), date);
                if (krw == null) {
                    continue;
                }
                if (date.isBefore(monthStart)) {
                    totals.previous += krw;
                } else {
                    totals.current += krw;
                    totals.add(subscription, subscription.getAmount(), krw);
                    amounts.merge(subscription.getCategory(), krw, Long::sum);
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

        BigDecimal changeRate = totals.previous == 0 ? null
                : ratio(totals.current - totals.previous, totals.previous);
        return new MonthlyStatisticsResponse(month.toString(), ExchangeRateService.KRW,
                totals.current, totals.previous, changeRate, totals.converted, totals.unconverted,
                List.copyOf(categories), totals.subscriptions());
    }

    private static BigDecimal ratio(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator).movePointRight(2)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private record Occurrence(Long subscriptionId, LocalDate date) {}

    /** 원화 합계와 환산 여부 집계 */
    private final class Totals {
        long current;
        long previous;
        boolean converted;
        int unconverted;
        /** 이번 달 구독별 결제 횟수·원래 금액·원화 금액 (순수 지출의 파티 정산 환산용) */
        private final Map<Long, long[]> bySubscription = new LinkedHashMap<>();
        private final Map<Long, String> currencies = new LinkedHashMap<>();

        void add(Subscription subscription, long amount, long krw) {
            long[] sums = bySubscription.computeIfAbsent(subscription.getId(), id -> new long[3]);
            sums[0]++;
            sums[1] += amount;
            sums[2] += krw;
            currencies.put(subscription.getId(), subscription.getCurrency());
        }

        List<SubscriptionBreakdown> subscriptions() {
            return bySubscription.entrySet().stream()
                    .map(e -> new SubscriptionBreakdown(e.getKey(), currencies.get(e.getKey()),
                            (int) e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                    .toList();
        }

        /** 원화 금액. 환율을 구할 수 없으면 null (합계에서 제외하고 건수만 셈) */
        Long krw(long amount, String currency, LocalDate date) {
            boolean foreign = currency != null && !ExchangeRateService.KRW.equalsIgnoreCase(currency.strip());
            if (!foreign) {
                return amount;
            }
            Long krw = exchangeRates.toKrw(amount, currency, date).orElse(null);
            if (krw == null) {
                unconverted++;
            } else {
                converted = true;
            }
            return krw;
        }
    }
}
