package com.moadok.server.party;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "parties", indexes = @Index(name = "idx_parties_owner", columnList = "owner_user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Party {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "owner_user_id", nullable = false) private Long ownerUserId;
    @Column(nullable = false) private Long subscriptionId;
    @Enumerated(EnumType.STRING)
    @Column(name = "party_role", nullable = false, length = 10)
    private PartyRole role;
    @Column(nullable = false) private long totalAmount;
    @Column(nullable = false) private int participantCount;
    @Column(nullable = false) private LocalDate periodAnchor;
    @Column(nullable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private LocalDateTime updatedAt;
    @OneToMany(mappedBy = "party", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<PartyMember> members = new ArrayList<>();

    public Party(Long ownerUserId, Long subscriptionId, PartyRole role,
                 long totalAmount, int participantCount, LocalDate periodAnchor) {
        this.ownerUserId = ownerUserId;
        updateSettings(subscriptionId, role, totalAmount, participantCount, periodAnchor);
    }
    public void updateSettings(Long subscriptionId, PartyRole role,
                               long totalAmount, int participantCount, LocalDate periodAnchor) {
        this.subscriptionId = subscriptionId;
        this.role = role;
        this.totalAmount = totalAmount;
        this.participantCount = participantCount;
        this.periodAnchor = periodAnchor;
        touch();
    }
    public void setMembers(List<String> names) {
        members.clear();
        for (String name : names) members.add(new PartyMember(this, name));
        touch();
    }
    public void setPeriodAnchor(LocalDate date) { periodAnchor = date; touch(); }
    public void touch() { updatedAt = now(); }
    @PrePersist void created() {
        if (createdAt == null) createdAt = now();
        if (updatedAt == null) updatedAt = now();
    }
    private static LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0); }
}
