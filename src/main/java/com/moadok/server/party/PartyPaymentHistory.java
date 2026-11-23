package com.moadok.server.party;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "party_payment_history", indexes = @Index(name = "idx_party_history", columnList = "party_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PartyPaymentHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "party_id", nullable = false) private Long partyId;
    @Column(nullable = false) private Long memberId;
    @Column(nullable = false, length = 20) private String memberName;
    @Column(nullable = false) private boolean previousPaid;
    @Column(nullable = false) private boolean paid;
    @Column(nullable = false, length = 12) private String reason;
    @Column(nullable = false, updatable = false) private LocalDateTime changedAt;

    public PartyPaymentHistory(PartyMember member, boolean paid, String reason) {
        this.partyId = member.getParty().getId();
        this.memberId = member.getId();
        this.memberName = member.getName();
        this.previousPaid = member.isPaid();
        this.paid = paid;
        this.reason = reason;
        this.changedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0);
    }
}
