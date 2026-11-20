package com.moadok.server.subscription.service;

import com.moadok.server.subscription.domain.BillingCycle;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Payment;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionSource;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SubscriptionWorkTest {
    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);

    @Test
    void recordsElapsedPaymentsOnceAndPreservesMonthlyBillingDay() {
        Subscription subscription = subscription(LocalDate.of(2026, 1, 31), BillingCycle.MONTHLY);
        when(subscriptions.findLockedById(1L)).thenReturn(Optional.of(subscription));
        SubscriptionService service = new SubscriptionService(subscriptions, payments);

        LocalDate date = LocalDate.of(2026, 3, 1);
        service.recordDue(1L, date);
        service.recordDue(1L, date);

        ArgumentCaptor<Payment> captured = ArgumentCaptor.forClass(Payment.class);
        verify(payments, times(2)).save(captured.capture());
        assertEquals(List.of(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)),
                captured.getAllValues().stream().map(Payment::getPaymentDate).toList());
        assertEquals(LocalDate.of(2026, 3, 31), subscription.getNextPaymentDate());
    }

    @Test
    void cancellationKeepsFirstCancellationDate() {
        Subscription subscription = subscription(LocalDate.of(2026, 1, 31), BillingCycle.MONTHLY);
        subscription.cancel(LocalDate.of(2026, 1, 1));
        subscription.cancel(LocalDate.of(2026, 1, 2));
        assertEquals(SubscriptionStatus.CANCELED, subscription.getStatus());
        assertEquals(LocalDate.of(2026, 1, 1), subscription.getCanceledDate());
    }

    @Test
    void calculatesRecordedAndUpcomingWeeklyPaymentsTogether() {
        Subscription active = subscription(LocalDate.of(2026, 11, 15), BillingCycle.WEEKLY);
        Subscription historical = subscription(LocalDate.of(2026, 10, 25), BillingCycle.WEEKLY);
        when(subscriptions.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                1L, SubscriptionStatus.ACTIVE)).thenReturn(List.of(active));
        when(payments.findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                1L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 1)))
                .thenReturn(List.of(new Payment(historical)));

        var response = new MonthlyStatisticsService(subscriptions, payments)
                .calculate(YearMonth.of(2026, 11));

        assertEquals(3000, response.totalAmount());
        assertEquals(new BigDecimal("200.00"), response.changeRate());
        var category = response.categories().stream()
                .filter(item -> item.category() == Category.VIDEO).findFirst().orElseThrow();
        assertEquals(1, category.count());
        assertEquals(new BigDecimal("100.00"), category.amountRatio());
    }

    private static Subscription subscription(LocalDate date, BillingCycle cycle) {
        return Subscription.builder().userId(1L).serviceName("Demo").amount(1000L)
                .nextPaymentDate(date).billingCycle(cycle).category(Category.VIDEO)
                .source(SubscriptionSource.MANUAL).build();
    }
}
