package com.moadok.server.party;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyRepository extends JpaRepository<Party, Long> {
    List<Party> findAllByOwnerUserIdOrderByIdDesc(Long ownerUserId);
    Optional<Party> findByIdAndOwnerUserId(Long id, Long ownerUserId);
}
