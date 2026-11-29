package com.moadok.server.auth;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.party.PartyService;
import com.moadok.server.profile.ProfileService;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.repository.PaymentRepository;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AccountDeletionServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final RefreshSessionRepository sessions = mock(RefreshSessionRepository.class);
    private final ProfileService profiles = mock(ProfileService.class);
    private final PartyService parties = mock(PartyService.class);
    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final AccountDeletionService service = new AccountDeletionService(
            users, sessions, profiles, parties, subscriptions, payments);

    @Test
    void deletesRelatedDataBeforeAccount() {
        Long id = 7L;
        UserAccount user = mock(UserAccount.class);
        Subscription one = mock(Subscription.class);
        Subscription two = mock(Subscription.class);
        when(one.getId()).thenReturn(21L);
        when(two.getId()).thenReturn(22L);
        when(users.findById(id)).thenReturn(Optional.of(user));
        when(subscriptions.findAllByUserIdOrderByNextPaymentDateAscIdAsc(id))
                .thenReturn(List.of(one, two));

        service.deleteAccount(id);

        InOrder sequence = inOrder(users, parties, subscriptions, payments, profiles, sessions);
        sequence.verify(users).findById(id);
        sequence.verify(parties).deleteAllForUser(id);
        sequence.verify(subscriptions).findAllByUserIdOrderByNextPaymentDateAscIdAsc(id);
        sequence.verify(payments).deleteAllBySubscriptionId(21L);
        sequence.verify(payments).flush();
        sequence.verify(subscriptions).delete(one);
        sequence.verify(payments).deleteAllBySubscriptionId(22L);
        sequence.verify(payments).flush();
        sequence.verify(subscriptions).delete(two);
        sequence.verify(subscriptions).flush();
        sequence.verify(profiles).deleteForUser(id);
        sequence.verify(sessions).deleteAllByUserId(id);
        sequence.verify(users).delete(user);
    }

    @Test
    void neverDeletesAnythingWhenUserDoesNotExist() {
        when(users.findById(999L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.deleteAccount(999L));
        verifyNoInteractions(parties, subscriptions, payments, profiles, sessions);
        verify(users, never()).delete(any());
    }

    @Test
    void cleansUpUploadedIconsAfterDeletingSubscriptions() {
        Long id = 8L;
        java.util.UUID icon = java.util.UUID.fromString("3f2b0c1e-0000-4000-8000-000000000001");
        Subscription uploaded = mock(Subscription.class);
        Subscription external = mock(Subscription.class);
        when(uploaded.getId()).thenReturn(31L);
        when(uploaded.getIconUrl()).thenReturn("/api/images/" + icon);
        when(external.getId()).thenReturn(32L);
        when(external.getIconUrl()).thenReturn("https://thumb.wikimedia.org/netflix.png");
        when(users.findById(id)).thenReturn(Optional.of(mock(UserAccount.class)));
        when(subscriptions.findAllByUserIdOrderByNextPaymentDateAscIdAsc(id)).thenReturn(List.of(uploaded, external));

        service.deleteAccount(id);

        // 구독·프로필을 모두 지운 뒤에 정리 (참조 확인이 정확하도록), 외부 아이콘은 대상 아님
        InOrder sequence = inOrder(subscriptions, profiles);
        sequence.verify(subscriptions).flush();
        sequence.verify(profiles).deleteForUser(id);
        sequence.verify(profiles).deleteUploadedImageIfUnused(icon);
        verify(profiles, times(1)).deleteUploadedImageIfUnused(org.mockito.ArgumentMatchers.any());
    }
}
