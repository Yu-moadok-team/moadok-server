package com.moadok.server.party;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.party.PartyDtos.PartyResponse;
import com.moadok.server.subscription.domain.BillingCycle;
import com.moadok.server.subscription.domain.Category;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.domain.SubscriptionSource;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PartyPaymentServiceTest {
    private final PartyRepository parties = mock(PartyRepository.class);
    private final PartyPaymentHistoryRepository history = mock(PartyPaymentHistoryRepository.class);
    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final PartyService service = new PartyService(parties, history, subscriptions);

    @BeforeEach
    void login() {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken("7", null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void hostCanMarkPaidAndHistoryIsSavedOnlyOnChange() {
        Party party = party(PartyRole.HOST, LocalDate.of(2026, 11, 30));
        givenParty(party, LocalDate.of(2026, 11, 30));
        Long memberId = party.getMembers().get(0).getId();

        PartyResponse response = service.markPaid(4L, memberId, true);
        assertEquals(Boolean.TRUE, response.members().get(0).paid());
        assertEquals(Long.valueOf(1L), response.unpaidCount());
        verify(history, times(1)).save(any(PartyPaymentHistory.class));

        service.markPaid(4L, memberId, true); // 멱등: 동일 상태라면 이력 추가 없음
        verify(history, times(1)).save(any(PartyPaymentHistory.class));
    }

    @Test
    void rejectsOtherUsersPartyAndUnknownMember() {
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.markPaid(4L, 10L, true));
        verifyNoInteractions(history);

        Party party = party(PartyRole.HOST, LocalDate.of(2026, 11, 30));
        givenParty(party, LocalDate.of(2026, 11, 30));
        assertThrows(BusinessException.class, () -> service.markPaid(4L, 999L, true));
    }

    @Test
    void memberPartyCannotSeeOrChangePaymentStates() {
        Party party = party(PartyRole.MEMBER, LocalDate.of(2026, 11, 30));
        givenParty(party, LocalDate.of(2026, 11, 30));
        PartyResponse response = service.find(4L);
        assertNull(response.members().get(0).paid());
        assertNull(response.unpaidCount());
        assertThrows(BusinessException.class, () -> service.markPaid(4L, 10L, true));
        assertThrows(BusinessException.class, () -> service.history(4L));
        verifyNoInteractions(history);
    }

    @Test
    void periodRolloverShowsUnpaidOnGetAndSchedulerPersistsReset() {
        Party party = party(PartyRole.HOST, LocalDate.of(2026, 11, 30));
        givenParty(party, LocalDate.of(2026, 12, 30));
        party.getMembers().get(0).setPaid(true);

        PartyResponse response = service.find(4L);
        assertEquals(Boolean.FALSE, response.members().get(0).paid());
        assertEquals(Long.valueOf(2L), response.unpaidCount());
        assertTrue(party.getMembers().get(0).isPaid()); // GET은 DB 상태를 수정하지 않음
        verifyNoInteractions(history);

        when(parties.findAll()).thenReturn(List.of(party));
        service.reconcilePaymentPeriods();
        assertFalse(party.getMembers().get(0).isPaid());
        assertEquals(LocalDate.of(2026, 12, 30), party.getPeriodAnchor());
        verify(history).save(any(PartyPaymentHistory.class));
        service.reconcilePaymentPeriods();
        verify(history, times(1)).save(any(PartyPaymentHistory.class));
    }

    @Test
    void deletingPartyRemovesHistoryFirst() {
        Party party = party(PartyRole.HOST, LocalDate.of(2026, 11, 30));
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(party));
        service.delete(4L);
        var order = inOrder(history, parties);
        order.verify(history).deleteAllByPartyId(4L);
        order.verify(parties).delete(party);
    }

    private void givenParty(Party party, LocalDate dueDate) {
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(party));
        when(subscriptions.findByIdAndUserId(3L, 7L))
                .thenReturn(Optional.of(subscription(dueDate)));
    }

    private static Party party(PartyRole role, LocalDate anchor) {
        Party party = new Party(7L, 3L, role, 18000L, 3, anchor);
        ReflectionTestUtils.setField(party, "id", 4L);
        party.setMembers(role == PartyRole.HOST ? List.of("철수", "영희") : List.of("호스트"));
        for (int i = 0; i < party.getMembers().size(); i++) {
            ReflectionTestUtils.setField(party.getMembers().get(i), "id", 10L + i);
        }
        return party;
    }

    private static Subscription subscription(LocalDate dueDate) {
        return Subscription.builder().userId(7L).serviceName("Netflix")
                .amount(18000L).nextPaymentDate(dueDate)
                .billingCycle(BillingCycle.MONTHLY).category(Category.VIDEO)
                .source(SubscriptionSource.MANUAL).build();
    }
}
