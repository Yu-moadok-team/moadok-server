
package com.moadok.server.subscription.service;

import com.moadok.server.exchange.ExchangeRateService;
import com.moadok.server.profile.ProfileService;
import com.moadok.server.subscription.dto.SubscriptionCreateRequest;
import java.util.UUID;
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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import com.moadok.server.subscription.dto.MonthlyStatisticsResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SubscriptionWorkTest {

    private final SubscriptionRepository subscriptions =
            mock(SubscriptionRepository.class);

    private final PaymentRepository payments =
            mock(PaymentRepository.class);

    // 각 테스트에서 회원 ID 1번이 로그인한 상황을 가정
    @BeforeEach
    void setUpAuthentication() {
        var context = SecurityContextHolder.createEmptyContext();

        context.setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "1", null, List.of()
                )
        );

        SecurityContextHolder.setContext(context);
    }

    // 테스트 종료 후 인증 정보 제거
    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recordsElapsedPaymentsOnceAndPreservesMonthlyBillingDay() {
        Subscription subscription = subscription(
                LocalDate.of(2026, 1, 31),
                BillingCycle.MONTHLY
        );

        // 스케줄러 스레드처럼 로그인 정보가 없는 상황에서도 기록되어야 함
        SecurityContextHolder.clearContext();
        when(subscriptions.findLockedById(1L))
                .thenReturn(Optional.of(subscription));

        SubscriptionService service =
                new SubscriptionService(subscriptions, payments, mock(ProfileService.class));

        LocalDate date = LocalDate.of(2026, 3, 1);

        service.recordDue(1L, date);
        service.recordDue(1L, date);

        ArgumentCaptor<Payment> captured =
                ArgumentCaptor.forClass(Payment.class);

        verify(payments, times(2)).save(captured.capture());

        assertEquals(
                List.of(
                        LocalDate.of(2026, 1, 31),
                        LocalDate.of(2026, 2, 28)
                ),
                captured.getAllValues().stream()
                        .map(Payment::getPaymentDate)
                        .toList()
        );

        assertEquals(
                LocalDate.of(2026, 3, 31),
                subscription.getNextPaymentDate()
        );
    }

    @Test
    void cancellationKeepsFirstCancellationDate() {
        Subscription subscription = subscription(
                LocalDate.of(2026, 1, 31),
                BillingCycle.MONTHLY
        );

        subscription.cancel(LocalDate.of(2026, 1, 1));
        subscription.cancel(LocalDate.of(2026, 1, 2));

        assertEquals(
                SubscriptionStatus.CANCELED,
                subscription.getStatus()
        );

        assertEquals(
                LocalDate.of(2026, 1, 1),
                subscription.getCanceledDate()
        );
    }

    @Test
    void calculatesRecordedAndUpcomingWeeklyPaymentsTogether() {
        Subscription active = subscription(
                LocalDate.of(2026, 11, 15),
                BillingCycle.WEEKLY
        );

        Subscription historical = subscription(
                LocalDate.of(2026, 10, 25),
                BillingCycle.WEEKLY
        );

        when(subscriptions.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                1L, SubscriptionStatus.ACTIVE
        )).thenReturn(List.of(active));

        when(payments.findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                1L,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 12, 1)
        )).thenReturn(List.of(new Payment(historical)));

        var response = new MonthlyStatisticsService(
                subscriptions, payments, mock(ExchangeRateService.class)
        ).calculate(YearMonth.of(2026, 11));

        assertEquals(3000, response.totalAmount());

        assertEquals(
                new BigDecimal("200.00"),
                response.changeRate()
        );

        var category = response.categories().stream()
                .filter(item -> item.category() == Category.VIDEO)
                .findFirst()
                .orElseThrow();

        assertEquals(1, category.count());

        assertEquals(
                new BigDecimal("100.00"),
                category.amountRatio()
        );
    }

    @Test
    void convertsForeignPaymentsToKrwAtPaymentDateRate() {
        Subscription usd = Subscription.builder()
                .userId(1L)
                .serviceName("Claude")
                .currency("USD")
                .amount(20L)
                .nextPaymentDate(LocalDate.of(2026, 12, 9))
                .billingCycle(BillingCycle.MONTHLY)
                .category(Category.AI)
                .source(SubscriptionSource.MANUAL)
                .build();
        Subscription krw = subscription(LocalDate.of(2026, 12, 20), BillingCycle.MONTHLY);
        ReflectionTestUtils.setField(usd, "id", 10L);
        ReflectionTestUtils.setField(krw, "id", 20L);

        when(subscriptions.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                1L, SubscriptionStatus.ACTIVE
        )).thenReturn(List.of(usd, krw));
        // 지난달(11/9) 실제 결제 내역 → 그날 환율, 이번 달(12/9) 예정 결제 → 그 날짜 기준 환율
        when(payments.findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                1L, LocalDate.of(2026, 11, 1), LocalDate.of(2027, 1, 1)
        )).thenReturn(List.of(new Payment(usd, LocalDate.of(2026, 11, 9), 20L)));

        ExchangeRateService rates = mock(ExchangeRateService.class);
        when(rates.toKrw(20L, "USD", LocalDate.of(2026, 11, 9))).thenReturn(Optional.of(28_000L));
        when(rates.toKrw(20L, "USD", LocalDate.of(2026, 12, 9))).thenReturn(Optional.of(29_000L));

        var response = new MonthlyStatisticsService(subscriptions, payments, rates)
                .calculate(YearMonth.of(2026, 12));

        assertEquals("KRW", response.currency());
        assertEquals(29_000 + 1_000, response.totalAmount());
        assertEquals(28_000, response.previousAmount());
        assertTrue(response.converted());
        assertEquals(0, response.unconvertedCount());
        // KRW 금액은 환율 서비스를 거치지 않음
        verify(rates, never()).toKrw(anyLong(), eq("KRW"), any());
        // 구독별 내역: 앱이 파티 정산 금액을 같은 환율로 환산하는 데 사용 (합 = totalAmount)
        assertEquals(List.of(
                new MonthlyStatisticsResponse.SubscriptionBreakdown(10L, "USD", 1, 20, 29_000),
                new MonthlyStatisticsResponse.SubscriptionBreakdown(20L, "KRW", 1, 1_000, 1_000)
        ), response.subscriptions());
    }

    @Test
    void excludesPaymentsWithoutExchangeRate() {
        Subscription usd = Subscription.builder()
                .userId(1L)
                .serviceName("Claude")
                .currency("USD")
                .amount(20L)
                .nextPaymentDate(LocalDate.of(2026, 12, 9))
                .billingCycle(BillingCycle.MONTHLY)
                .category(Category.AI)
                .source(SubscriptionSource.MANUAL)
                .build();
        when(subscriptions.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                1L, SubscriptionStatus.ACTIVE
        )).thenReturn(List.of(usd));
        ExchangeRateService rates = mock(ExchangeRateService.class);
        when(rates.toKrw(anyLong(), any(), any())).thenReturn(Optional.empty());

        var response = new MonthlyStatisticsService(subscriptions, payments, rates)
                .calculate(YearMonth.of(2026, 12));

        assertEquals(0, response.totalAmount());
        assertFalse(response.converted());
        assertEquals(1, response.unconvertedCount());
    }

    private static Subscription subscription(
            LocalDate date,
            BillingCycle cycle
    ) {
        return Subscription.builder()
                .userId(1L)
                .serviceName("Demo")
                .amount(1000L)
                .nextPaymentDate(date)
                .billingCycle(cycle)
                .category(Category.VIDEO)
                .source(SubscriptionSource.MANUAL)
                .build();
    }

    // ---- 직접 올린 아이콘 정리 (FN-23) ----

    private static final UUID OLD_ICON = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID NEW_ICON = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private Subscription withIcon(String iconUrl) {
        return Subscription.builder()
                .userId(1L).serviceName("My Gym").iconUrl(iconUrl).amount(50_000L)
                .nextPaymentDate(LocalDate.now().plusDays(10)).billingCycle(BillingCycle.MONTHLY)
                .category(Category.ETC).source(SubscriptionSource.MANUAL).build();
    }

    private SubscriptionCreateRequest request(String iconUrl) {
        return new SubscriptionCreateRequest("My Gym", iconUrl, "KRW", 50_000L, BillingCycle.MONTHLY,
                LocalDate.now().plusDays(10), null, null, Category.ETC, null, null);
    }

    @Test
    void replacingUploadedIconCleansUpOldFile() {
        ProfileService images = mock(ProfileService.class);
        when(subscriptions.findLockedByIdAndUserId(1L, 1L)).thenReturn(Optional.of(withIcon("/api/images/" + OLD_ICON)));

        new SubscriptionService(subscriptions, payments, images).update(1L, request("/api/images/" + NEW_ICON));

        verify(subscriptions).flush();
        verify(images).deleteUploadedImageIfUnused(OLD_ICON);
        verify(images, never()).deleteUploadedImageIfUnused(NEW_ICON);
    }

    @Test
    void keepingSameIconOrExternalIconCleansUpNothing() {
        ProfileService images = mock(ProfileService.class);
        SubscriptionService service = new SubscriptionService(subscriptions, payments, images);

        when(subscriptions.findLockedByIdAndUserId(1L, 1L)).thenReturn(Optional.of(withIcon("/api/images/" + OLD_ICON)));
        service.update(1L, request("/api/images/" + OLD_ICON));

        when(subscriptions.findLockedByIdAndUserId(1L, 1L)).thenReturn(Optional.of(withIcon("https://thumb.wikimedia.org/a.png")));
        service.update(1L, request(null));

        verify(images, never()).deleteUploadedImageIfUnused(any());
    }

    @Test
    void deletingSubscriptionCleansUpUploadedIcon() {
        ProfileService images = mock(ProfileService.class);
        when(subscriptions.findLockedByIdAndUserId(1L, 1L)).thenReturn(Optional.of(withIcon("/api/images/" + OLD_ICON)));

        new SubscriptionService(subscriptions, payments, images).delete(1L);

        verify(images).deleteUploadedImageIfUnused(OLD_ICON);
    }
}
