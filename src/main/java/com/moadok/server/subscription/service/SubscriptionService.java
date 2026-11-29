package com.moadok.server.subscription.service;

import com.moadok.server.auth.CurrentUser;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.image.UploadedImages;
import com.moadok.server.profile.ProfileService;
import com.moadok.server.subscription.domain.Payment;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.dto.PaymentResponse;
import com.moadok.server.subscription.dto.SubscriptionBatchItemRequest;
import com.moadok.server.subscription.dto.SubscriptionBatchRequest;
import com.moadok.server.subscription.dto.SubscriptionBatchResponse;
import com.moadok.server.subscription.dto.SubscriptionCreateRequest;
import com.moadok.server.subscription.dto.SubscriptionResponse;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    // 직접 올린 아이콘(FN-23)을 바꾸거나 구독을 지우면 더 이상 쓰지 않는 이미지 파일 정리
    private final ProfileService images;

    // 구독 생성
    @Transactional
    public SubscriptionResponse create(SubscriptionCreateRequest request) {
        Long userId = CurrentUser.id();

        Subscription saved = subscriptionRepository.save(
                request.toEntity(userId)
        );

        return SubscriptionResponse.from(saved);
    }

    // 구독 일괄 생성
    @Transactional
    public SubscriptionBatchResponse createBatch(SubscriptionBatchRequest request) {
        Long userId = CurrentUser.id();

        List<Subscription> entities = request.subscriptions().stream()
                .map(item -> item.toEntity(userId))
                .toList();

        List<Subscription> saved = subscriptionRepository.saveAll(entities);

        // 메일에서 확인한 지난 결제를 결제 내역으로 저장 → 등록 전 지출도 이번 달·지난달 통계에 반영
        LocalDate today = today();
        for (int i = 0; i < saved.size(); i++) {
            Subscription subscription = saved.get(i);
            Set<LocalDate> dates = new HashSet<>();   // 같은 날 결제는 1건 (DB 유니크 제약과 동일)
            for (SubscriptionBatchItemRequest.PastPayment past : request.subscriptions().get(i).pastPaymentsOrEmpty()) {
                if (!past.paymentDate().isAfter(today) && dates.add(past.paymentDate())) {
                    paymentRepository.save(new Payment(subscription, past.paymentDate(), past.amount()));
                }
            }
        }

        return SubscriptionBatchResponse.from(saved);
    }

    // 로그인 회원의 구독 목록 조회
    public List<SubscriptionResponse> findAll(SubscriptionStatus status) {
        Long userId = CurrentUser.id();

        List<Subscription> subscriptions = (status == null)
                ? subscriptionRepository.findAllByUserIdOrderByNextPaymentDateAscIdAsc(userId)
                : subscriptionRepository.findAllByUserIdAndStatusOrderByNextPaymentDateAscIdAsc(
                        userId, status
                );

        return subscriptions.stream()
                .map(SubscriptionResponse::from)
                .toList();
    }

    // 구독 상세 조회
    public SubscriptionResponse findById(Long id) {
        return SubscriptionResponse.from(findOwned(id));
    }

    // 구독 수정
    @Transactional
    public SubscriptionResponse update(Long id, SubscriptionCreateRequest request) {
        Subscription subscription = lockOwned(id);

        recordDue(subscription, today());

        String previousIcon = subscription.getIconUrl();
        subscription.updateDetails(
                request.toEntity(CurrentUser.id())
        );
        cleanUpReplacedIcon(previousIcon, subscription.getIconUrl());

        return SubscriptionResponse.from(subscription);
    }

    // 구독 상태 변경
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

    // 구독 삭제
    @Transactional
    public void delete(Long id) {
        Subscription subscription = lockOwned(id);

        paymentRepository.deleteAllBySubscriptionId(id);
        paymentRepository.flush();

        String icon = subscription.getIconUrl();
        subscriptionRepository.delete(subscription);
        cleanUpReplacedIcon(icon, null);
    }

    /** 이전 아이콘이 우리 서버에 올린 이미지이고 새 아이콘과 다르면, 아무도 쓰지 않을 때 파일 삭제 */
    private void cleanUpReplacedIcon(String previousIcon, String currentIcon) {
        UploadedImages.idOf(previousIcon)
                .filter(id -> !id.equals(UploadedImages.idOf(currentIcon).orElse(null)))
                .ifPresent(id -> {
                    subscriptionRepository.flush();   // 참조 확인이 바뀐 주소를 보도록
                    images.deleteUploadedImageIfUnused(id);
                });
    }

    // 구독 결제 내역 조회
    public List<PaymentResponse> payments(Long id) {
        findOwned(id);

        return paymentRepository.findTop3BySubscriptionIdOrderByPaymentDateDesc(id)
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }

    // 스케줄러(PaymentSchedule) 전용: 결제일이 지난 구독의 결제 기록 처리
    // 스케줄러 스레드에는 로그인 사용자가 없으므로 소유자 조건 없이 조회합니다.
    // 사용자 요청 경로에서는 호출하지 마세요 (소유권 검증이 없습니다).
    @Transactional
    public void recordDue(Long id, LocalDate date) {
        subscriptionRepository.findLockedById(id)
                .ifPresent(subscription -> recordDue(subscription, date));
    }

    // 결제 예정일이 지난 구독의 결제 내역 생성
    private void recordDue(Subscription subscription, LocalDate date) {
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            return;
        }

        while (subscription.getNextPaymentDate().isBefore(date)) {
            if (!paymentRepository.existsBySubscriptionIdAndPaymentDate(
                    subscription.getId(),
                    subscription.getNextPaymentDate())) {

                paymentRepository.save(new Payment(subscription));
            }

            subscription.advancePaymentDate();
        }
    }

    // 본인 구독만 조회
    private Subscription findOwned(Long id) {
        return subscriptionRepository.findByIdAndUserId(
                id, CurrentUser.id()
        ).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    // 본인 구독만 잠금 후 조회
    private Subscription lockOwned(Long id) {
        return subscriptionRepository.findLockedByIdAndUserId(
                id, CurrentUser.id()
        ).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }
}
