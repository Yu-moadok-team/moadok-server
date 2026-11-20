package com.moadok.server.subscription.service;

import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.dto.SubscriptionCreateRequest;
import com.moadok.server.subscription.dto.SubscriptionResponse;
import com.moadok.server.subscription.repository.SubscriptionRepository;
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
}