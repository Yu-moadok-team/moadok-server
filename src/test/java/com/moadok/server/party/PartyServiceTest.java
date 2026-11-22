package com.moadok.server.party;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.party.PartyDtos.PartyRequest;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PartyServiceTest {
    private final PartyRepository parties = mock(PartyRepository.class);
    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final PartyPaymentHistoryRepository history = mock(PartyPaymentHistoryRepository.class);
    private final PartyService service = new PartyService(parties, history, subscriptions);

    @BeforeEach
    void login() {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken("7", null, List.of()));
        SecurityContextHolder.setContext(context);
        when(parties.saveAndFlush(any(Party.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void hostUsesSubscriptionAmountAndRoundsPerPerson() {
        when(subscriptions.findByIdAndUserId(3L, 7L))
                .thenReturn(Optional.of(subscription(7L, 17000L)));

        PartyResponse response = service.create(
                new PartyRequest(3L, PartyRole.HOST, null, 3, List.of(" 철수 ", "영희")));

        assertEquals(17000, response.totalAmount());
        assertEquals(5667, response.perPersonAmount());
        assertEquals(11334, response.receivableAmount());
        assertEquals(0, response.payableAmount());
        assertEquals(List.of("철수", "영희"),
                response.members().stream().map(member -> member.name()).toList());
        verify(parties).saveAndFlush(any(Party.class));
    }

    @Test
    void memberPaysOneShareAndOnlyEntersHostName() {
        when(subscriptions.findByIdAndUserId(3L, 7L))
                .thenReturn(Optional.of(subscription(7L, 12000L)));

        PartyResponse response = service.create(
                new PartyRequest(3L, PartyRole.MEMBER, 17000L, 3, List.of("호스트")));

        assertEquals(5667, response.payableAmount());
        assertEquals(0, response.receivableAmount());
        assertEquals(1, response.members().size());
    }

    @Test
    void rejectsInvalidParticipantCount() {
        assertThrows(BusinessException.class, () -> service.create(
                new PartyRequest(3L, PartyRole.HOST, 12000L, 1, List.of())));
        assertThrows(BusinessException.class, () -> service.create(
                new PartyRequest(3L, PartyRole.HOST, 12000L, 7, List.of("a","b","c","d","e","f"))));
        verifyNoInteractions(subscriptions);
    }

    @Test
    void rejectsWrongHostMemberCountAndBlankNames() {
        assertThrows(BusinessException.class, () -> service.create(
                new PartyRequest(3L, PartyRole.HOST, 12000L, 3, List.of("a"))));
        assertThrows(BusinessException.class, () -> service.create(
                new PartyRequest(3L, PartyRole.MEMBER, 12000L, 2, List.of("  "))));
        verifyNoInteractions(subscriptions);
    }

    @Test
    void rejectsOtherUsersSubscription() {
        when(subscriptions.findByIdAndUserId(3L, 7L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.create(
                new PartyRequest(3L, PartyRole.HOST, 12000L, 2, List.of("a"))));
        verify(parties, never()).saveAndFlush(any(Party.class));
    }

    @Test
    void refusesToReadOtherUsersParty() {
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.find(4L));
    }

    @Test
    void updateRequiresOwnedSubscription() {
        Party existing = new Party(7L, 3L, PartyRole.HOST, 17000L, 2,
                LocalDate.of(2026, 11, 30));
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(existing));
        when(subscriptions.findByIdAndUserId(5L, 7L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> service.update(4L,
                new PartyRequest(5L, PartyRole.HOST, 12000L, 2, List.of("a"))));
    }

    @Test
    void updateChangesRoleNamesAndAmount() {
        Party existing = new Party(7L, 3L, PartyRole.HOST, 17000L, 3,
                LocalDate.of(2026, 11, 30));
        existing.setMembers(List.of("철수", "영희"));
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(existing));
        when(subscriptions.findByIdAndUserId(3L, 7L))
                .thenReturn(Optional.of(subscription(7L, 12000L)));

        PartyResponse response = service.update(4L,
                new PartyRequest(3L, PartyRole.MEMBER, 15000L, 3, List.of("호스트")));

        assertEquals(PartyRole.MEMBER, response.role());
        assertEquals(15000, response.totalAmount());
        assertEquals(5000, response.payableAmount());
        assertEquals(List.of("호스트"),
                response.members().stream().map(member -> member.name()).toList());
    }

    @Test
    void findReturnsOwnedPartyWithoutWriting() {
        Party existing = new Party(7L, 3L, PartyRole.HOST, 17000L, 2,
                LocalDate.of(2026, 11, 30));
        existing.setMembers(List.of("철수"));
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(existing));
        when(subscriptions.findByIdAndUserId(3L, 7L))
                .thenReturn(Optional.of(subscription(7L, 17000L)));

        PartyResponse response = service.find(4L);

        assertEquals(8500, response.perPersonAmount());
        assertEquals(1, response.members().size());
        verify(parties, never()).saveAndFlush(any(Party.class));
    }

    @Test
    void deleteRequiresOwnership() {
        Party owned = new Party(7L, 3L, PartyRole.HOST, 17000L, 2,
                LocalDate.of(2026, 11, 30));
        when(parties.findByIdAndOwnerUserId(4L, 7L)).thenReturn(Optional.of(owned));
        service.delete(4L);
        verify(parties).delete(owned);
    }

    @Test
    void listOnlyRequestsOwnParties() {
        when(parties.findAllByOwnerUserIdOrderByIdDesc(7L)).thenReturn(List.of());
        assertTrue(service.findAll().isEmpty());
        verify(parties).findAllByOwnerUserIdOrderByIdDesc(7L);
    }

    private static Subscription subscription(Long userId, Long amount) {
        return Subscription.builder().userId(userId).serviceName("Netflix")
                .amount(amount).nextPaymentDate(LocalDate.of(2026, 11, 30))
                .billingCycle(BillingCycle.MONTHLY).category(Category.VIDEO)
                .source(SubscriptionSource.MANUAL).build();
    }
}
