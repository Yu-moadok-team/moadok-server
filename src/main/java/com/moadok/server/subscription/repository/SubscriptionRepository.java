package com.moadok.server.subscription.repository;

import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    List<Subscription> findAllByUserIdOrderByNextPaymentDateAscIdAsc(Long userId);

    List<Subscription> findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
            Long userId, SubscriptionStatus status);

    // 다른 사용자의 구독에 접근하지 못하도록 소유자까지 함께 조회
    Optional<Subscription> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subscription> findLockedByIdAndUserId(Long id, Long userId);

    @Query("""
            select s.id from Subscription s
            where s.status = :status and s.nextPaymentDate < :date
            order by s.id
            """)
    List<Long> findDueIds(SubscriptionStatus status, LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subscription> findLockedById(Long id);

    /** 업로드 이미지(/api/images/{id})를 아이콘으로 쓰는 구독이 있는지. 이미지 파일 삭제 전 확인용 */
    boolean existsByIconUrlContaining(String imageId);
}
