package com.moadok.server.subscription.service;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.subscription.domain.Subscription;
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
    private static final Long TEMP_USER_ID = 1L;

    private final SubscriptionRepository subscriptionRepository;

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

    // 없거나 내 구독이 아니면 404 (다른 사람 구독의 존재 여부를 알려 주지 않음)
    public SubscriptionResponse findById(Long id) {
        Subscription subscription = subscriptionRepository.findByIdAndUserId(id, TEMP_USER_ID)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return SubscriptionResponse.from(subscription);
    }
}