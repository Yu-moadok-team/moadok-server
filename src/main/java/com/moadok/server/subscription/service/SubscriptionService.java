package com.moadok.server.subscription.service;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.subscription.domain.Payment;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.dto.PaymentResponse;
import com.moadok.server.subscription.repository.PaymentRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.dto.SubscriptionBatchRequest;
import com.moadok.server.subscription.dto.SubscriptionBatchResponse;
import com.moadok.server.subscription.dto.SubscriptionCreateRequest;
import com.moadok.server.subscription.dto.SubscriptionResponse;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    // TODO: JWT 인증 구현 후 로그인한 사용자 ID로 교체
    static final Long TEMP_USER_ID = 1L;

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;

    @Transactional
    public SubscriptionResponse create(SubscriptionCreateRequest request) {
        Subscription saved = subscriptionRepository.save(request.toEntity(TEMP_USER_ID));
        return SubscriptionResponse.from(saved);
    }

    // 전부 저장하거나 전부 저장하지 않음 (중간에 예외가 나면 롤백)
    @Transactional
    public SubscriptionBatchResponse createBatch(SubscriptionBatchRequest request) {
        List<Subscription> entities = request.subscriptions().stream()
                .map(item -> item.toEntity(TEMP_USER_ID))
                .toList();
        List<Subscription> saved = subscriptionRepository.saveAll(entities);
        return SubscriptionBatchResponse.from(saved);
    }

    public List<SubscriptionResponse> findAll(SubscriptionStatus status) {
        List<Subscription> subscriptions = (status == null)
                ? subscriptionRepository.findAllByUserIdOrderByNextPaymentDateAscIdAsc(TEMP_USER_ID)
                : subscriptionRepository.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                TEMP_USER_ID, status);
        return subscriptions.stream()
                .map(SubscriptionResponse::from)
                .toList();
    }


    public SubscriptionResponse findById(Long id) {
        return SubscriptionResponse.from(findOwned(id));
    }

    @Transactional
    public SubscriptionResponse update(Long id, SubscriptionCreateRequest request) {
        Subscription subscription = lockOwned(id);
        recordDue(subscription, today());
        subscription.updateDetails(request.toEntity(TEMP_USER_ID));
        return SubscriptionResponse.from(subscription);
    }

    @Transactional
    public SubscriptionResponse changeStatus(Long id, SubscriptionStatus status) {
        if (status != SubscriptionStatus.CANCELED) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Subscription subscription = lockOwned(id);
        LocalDate date = today();
        recordDue(subscription, date);
        subscription.cancel(date);
        return SubscriptionResponse.from(subscription);
    }

    @Transactional
    public void delete(Long id) {
        Subscription subscription = lockOwned(id);
        paymentRepository.deleteAllBySubscriptionId(id);
        paymentRepository.flush();
        subscriptionRepository.delete(subscription);
    }

    public List<PaymentResponse> payments(Long id) {
        findOwned(id);
        return paymentRepository.findTop3BySubscriptionIdOrderByPaymentDateDesc(id)
                .stream().map(PaymentResponse::from).toList();
    }

    @Transactional
    public void recordDue(Long id, LocalDate date) {
        subscriptionRepository.findLockedById(id)
                .ifPresent(subscription -> recordDue(subscription, date));
    }

    private void recordDue(Subscription subscription, LocalDate date) {
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            return;
        }
        while (subscription.getNextPaymentDate().isBefore(date)) {
            if (!paymentRepository.existsBySubscriptionIdAndPaymentDate(
                    subscription.getId(), subscription.getNextPaymentDate())) {
                paymentRepository.save(new Payment(subscription));
            }
            subscription.advancePaymentDate();
        }
    }

    private Subscription findOwned(Long id) {
        return subscriptionRepository.findByIdAndUserId(id, TEMP_USER_ID)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private Subscription lockOwned(Long id) {
        return subscriptionRepository.findLockedByIdAndUserId(id, TEMP_USER_ID)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }
}
