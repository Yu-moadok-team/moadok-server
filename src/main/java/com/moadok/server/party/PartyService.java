package com.moadok.server.party;

import com.moadok.server.auth.CurrentUser;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.party.PartyDtos.MemberResponse;
import com.moadok.server.party.PartyDtos.PartyRequest;
import com.moadok.server.party.PartyDtos.PartyResponse;
import com.moadok.server.party.PartyDtos.PaymentHistoryResponse;
import com.moadok.server.subscription.domain.Subscription;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PartyService {
    private final PartyRepository parties;
    private final PartyPaymentHistoryRepository history;
    private final SubscriptionRepository subscriptions;

    @Transactional
    public PartyResponse create(PartyRequest request) {
        validate(request);
        Long userId = CurrentUser.id();
        Subscription subscription = ownedSubscription(request.subscriptionId(), userId);
        long amount = totalAmount(request, subscription);
        Party party = new Party(userId, subscription.getId(), request.role(),
                amount, request.participantCount(), subscription.getNextPaymentDate());
        party.setMembers(normalize(request.members()));
        return response(parties.saveAndFlush(party), subscription);
    }

    @Transactional
    public PartyResponse update(Long partyId, PartyRequest request) {
        validate(request);
        Long userId = CurrentUser.id();
        Party party = owned(partyId, userId);
        Subscription subscription = ownedSubscription(request.subscriptionId(), userId);
        long amount = totalAmount(request, subscription);
        // FN-16의 수정 방식 유지: 파티원 목록 교체 시 납부 상태도 새로 시작합니다.
        party.updateSettings(subscription.getId(), request.role(), amount,
                request.participantCount(), subscription.getNextPaymentDate());
        party.setMembers(normalize(request.members()));
        return response(parties.saveAndFlush(party), subscription);
    }

    @Transactional(readOnly = true)
    public List<PartyResponse> findAll() {
        Long userId = CurrentUser.id();
        return parties.findAllByOwnerUserIdOrderByIdDesc(userId).stream()
                .map(party -> response(party, ownedSubscription(party.getSubscriptionId(), userId)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PartyResponse find(Long partyId) {
        Long userId = CurrentUser.id();
        Party party = owned(partyId, userId);
        return response(party, ownedSubscription(party.getSubscriptionId(), userId));
    }

    @Transactional
    public PartyResponse markPaid(Long partyId, Long memberId, boolean paid) {
        Long userId = CurrentUser.id();
        Party party = owned(partyId, userId);
        if (party.getRole() != PartyRole.HOST) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        Subscription subscription = ownedSubscription(party.getSubscriptionId(), userId);
        synchronizePeriod(party, subscription);
        PartyMember member = party.getMembers().stream()
                .filter(item -> Objects.equals(item.getId(), memberId))
                .findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (member.isPaid() != paid) {
            history.save(new PartyPaymentHistory(member, paid, "MANUAL"));
            member.setPaid(paid);
            party.touch();
        }
        return response(party, subscription);
    }

    @Transactional(readOnly = true)
    public List<PaymentHistoryResponse> history(Long partyId) {
        Party party = owned(partyId, CurrentUser.id());
        if (party.getRole() != PartyRole.HOST) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return history.findAllByPartyIdOrderByIdDesc(partyId).stream()
                .map(h -> new PaymentHistoryResponse(h.getId(), h.getMemberId(), h.getMemberName(),
                        h.isPreviousPaid(), h.isPaid(), h.getReason(), h.getChangedAt()))
                .toList();
    }

    @Transactional
    public void delete(Long partyId) {
        Party party = owned(partyId, CurrentUser.id());
        history.deleteAllByPartyId(partyId);
        parties.delete(party);
    }

    /** Removes the given user's parties and their payment-change histories on account deletion. */
    @Transactional
    public void deleteAllForUser(Long userId) {
        for (Party party : parties.findAllByOwnerUserIdOrderByIdDesc(userId)) {
            history.deleteAllByPartyId(party.getId());
            parties.delete(party); // cascades to party_members
        }
        parties.flush();
    }

    /** GET 요청에서 DB를 수정하지 않고, 주기 변경은 스케줄러/상태 변경 시 반영합니다. */
    @Transactional
    public void reconcilePaymentPeriods() {
        for (Party party : parties.findAll()) {
            subscriptions.findByIdAndUserId(party.getSubscriptionId(), party.getOwnerUserId())
                    .ifPresent(subscription -> synchronizePeriod(party, subscription));
        }
    }

    private void synchronizePeriod(Party party, Subscription subscription) {
        if (Objects.equals(party.getPeriodAnchor(), subscription.getNextPaymentDate())) {
            return;
        }
        if (party.getRole() == PartyRole.HOST) {
            for (PartyMember member : party.getMembers()) {
                if (member.isPaid()) {
                    history.save(new PartyPaymentHistory(member, false, "RESET"));
                    member.setPaid(false);
                }
            }
        }
        party.setPeriodAnchor(subscription.getNextPaymentDate());
    }

    private Party owned(Long partyId, Long userId) {
        return parties.findByIdAndOwnerUserId(partyId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private Subscription ownedSubscription(Long subscriptionId, Long userId) {
        return subscriptions.findByIdAndUserId(subscriptionId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private static long totalAmount(PartyRequest request, Subscription subscription) {
        Long amount = request.totalAmount() == null ? subscription.getAmount() : request.totalAmount();
        if (amount == null || amount <= 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "총 요금은 1원 이상이어야 합니다");
        }
        return amount;
    }

    private static void validate(PartyRequest request) {
        if (request == null || request.subscriptionId() == null || request.subscriptionId() <= 0
                || request.role() == null || request.participantCount() < 2
                || request.participantCount() > 6 || request.members() == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        int requiredNames = request.role() == PartyRole.HOST
                ? request.participantCount() - 1 : 1;
        if (request.members().size() != requiredNames) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "호스트는 자신을 제외한 파티원 이름을, 멤버는 호스트 이름 1개를 입력해 주세요");
        }
        for (String name : request.members()) {
            if (name == null || name.isBlank() || name.strip().length() > 20) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "파티원 이름은 1~20자입니다");
            }
        }
    }

    private static List<String> normalize(List<String> names) {
        return names.stream().map(String::strip).toList();
    }

    private static PartyResponse response(Party party, Subscription subscription) {
        long perPerson = BigDecimal.valueOf(party.getTotalAmount())
                .divide(BigDecimal.valueOf(party.getParticipantCount()), 0, RoundingMode.HALF_UP)
                .longValueExact();
        boolean isHost = party.getRole() == PartyRole.HOST;
        // 스케줄러 실행 전에도 GET 응답은 새 결제 주기의 미납 상태를 표시합니다.
        boolean periodChanged = !Objects.equals(party.getPeriodAnchor(), subscription.getNextPaymentDate());
        List<MemberResponse> members = party.getMembers().stream()
                .map(member -> new MemberResponse(member.getId(), member.getName(),
                        isHost ? (periodChanged ? false : member.isPaid()) : null))
                .toList();
        Long unpaidCount = isHost ? members.stream().filter(m -> !Boolean.TRUE.equals(m.paid())).count() : null;
        return new PartyResponse(party.getId(), party.getSubscriptionId(),
                subscription.getServiceName(), party.getRole(), party.getTotalAmount(),
                party.getParticipantCount(), perPerson,
                isHost ? perPerson * (party.getParticipantCount() - 1) : 0,
                isHost ? 0 : perPerson, unpaidCount, subscription.getNextPaymentDate(),
                members, party.getCreatedAt(), party.getUpdatedAt());
    }
}
