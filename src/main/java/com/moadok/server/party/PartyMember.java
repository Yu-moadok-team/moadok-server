package com.moadok.server.party;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "party_members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PartyMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "party_id", nullable = false)
    private Party party;
    @Column(nullable = false, length = 20)
    private String name;
    @Column(nullable = false)
    private boolean paid;

    PartyMember(Party party, String name) { this.party = party; this.name = name; this.paid = false; }
    public void setPaid(boolean paid) { this.paid = paid; }
}
