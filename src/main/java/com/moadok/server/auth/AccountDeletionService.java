package com.moadok.server.auth;

import com.moadok.server.image.UploadedImages;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.party.PartyService;
import com.moadok.server.profile.ProfileService;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountDeletionService {
    private final UserRepository users;
    private final RefreshSessionRepository sessions;
    private final ProfileService profiles;
    private final PartyService parties;
    private final SubscriptionRepository subscriptions;
    private final PaymentRepository payments;

    /** Deletes only the authenticated account's data in one database transaction. */
    @Transactional
    public void deleteAccount(Long userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        // Party payment history -> party members -> parties.
        parties.deleteAllForUser(userId);

        // Subscription payments must be removed before their subscriptions.
        Set<UUID> uploadedIcons = new LinkedHashSet<>();   // 직접 올린 아이콘(FN-23)은 계정 삭제 후 정리
        for (Subscription subscription : subscriptions.findAllByUserIdOrderByNextPaymentDateAscIdAsc(userId)) {
            UploadedImages.idOf(subscription.getIconUrl()).ifPresent(uploadedIcons::add);
            payments.deleteAllBySubscriptionId(subscription.getId());
            payments.flush();
            subscriptions.delete(subscription);
        }
        subscriptions.flush();

        // Profile and refresh sessions are deleted before the account.
        profiles.deleteForUser(userId);
        sessions.deleteAllByUserId(userId);
        users.delete(user);

        // 다른 사용자의 프로필·구독이 같은 이미지를 쓰지 않을 때만, DB 커밋 후 파일 삭제
        uploadedIcons.forEach(profiles::deleteUploadedImageIfUnused);

        // Google permission revocation + on-device data/notification cleanup are FE's responsibility.
    }
}
