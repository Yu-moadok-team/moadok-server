package com.moadok.server.party;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyPaymentHistoryRepository extends JpaRepository<PartyPaymentHistory, Long> {
    List<PartyPaymentHistory> findAllByPartyIdOrderByIdDesc(Long partyId);
    void deleteAllByPartyId(Long partyId);
}
