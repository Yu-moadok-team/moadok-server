package com.moadok.server.auth;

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
        for (Subscription subscription : subscriptions.findAllByUserIdOrderByNextPaymentDateAscIdAsc(userId)) {
            payments.deleteAllBySubscriptionId(subscription.getId());
            payments.flush();
            subscriptions.delete(subscription);
        }
        subscriptions.flush();

        // Profile and refresh sessions are deleted before the account.
        profiles.deleteForUser(userId);
        sessions.deleteAllByUserId(userId);
        users.delete(user);

        // Google permission revocation + on-device data/notification cleanup are FE's responsibility.
    }
}
