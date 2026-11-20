package com.moadok.server.subscription.repository;

import com.moadok.server.subscription.domain.Payment;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findTop3BySubscriptionIdOrderByPaymentDateDesc(Long subscriptionId);

    List<Payment> findAllBySubscriptionUserIdAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
            Long userId, LocalDate start, LocalDate end);

    boolean existsBySubscriptionIdAndPaymentDate(Long subscriptionId, LocalDate date);

    void deleteAllBySubscriptionId(Long subscriptionId);
}
