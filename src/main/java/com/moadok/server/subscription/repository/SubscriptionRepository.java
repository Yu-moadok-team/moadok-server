package com.moadok.server.subscription.repository;

import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    List<Subscription> findAllByUserIdOrderByNextPaymentDateAscIdAsc(Long userId);

    List<Subscription> findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
            Long userId, SubscriptionStatus status);

    // 다른 사용자의 구독에 접근하지 못하도록 소유자까지 함께 조회
    Optional<Subscription> findByIdAndUserId(Long id, Long userId);
}