package com.moadok.server.subscription.service;

import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentSchedule {
    private final SubscriptionRepository repository;
    private final SubscriptionService service;

    @Scheduled(initialDelay = 0, fixedDelayString = "${moadok.payments.interval-ms:60000}")
    public void recordDuePayments() {
        LocalDate date = SubscriptionService.today();
        for (Long id : repository.findDueIds(SubscriptionStatus.ACTIVE, date)) {
            try {
                service.recordDue(id, date);
            } catch (RuntimeException e) {
                log.error("구독 결제 기록에 실패했습니다. subscriptionId={}", id, e);
            }
        }
    }
}
