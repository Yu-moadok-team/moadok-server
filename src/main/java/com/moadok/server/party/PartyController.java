package com.moadok.server.party;

import com.moadok.server.party.PartyDtos.PartyRequest;
import com.moadok.server.party.PartyDtos.PartyResponse;
import com.moadok.server.party.PartyDtos.PaymentStatusRequest;
import com.moadok.server.party.PartyDtos.PaymentHistoryResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parties")
@RequiredArgsConstructor
public class PartyController {
    private final PartyService service;

    @PostMapping
    public ResponseEntity<PartyResponse> create(@Valid @RequestBody PartyRequest request) {
        PartyResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/parties/" + response.id())).body(response);
    }

    @GetMapping
    public List<PartyResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{partyId}")
    public PartyResponse find(@PathVariable Long partyId) {
        return service.find(partyId);
    }

    @PutMapping("/{partyId}")
    public PartyResponse update(@PathVariable Long partyId, @Valid @RequestBody PartyRequest request) {
        return service.update(partyId, request);
    }

    @PatchMapping("/{partyId}/members/{memberId}")
    public PartyResponse changePaymentStatus(@PathVariable Long partyId,
            @PathVariable Long memberId, @Valid @RequestBody PaymentStatusRequest request) {
        return service.markPaid(partyId, memberId, request.paid());
    }

    @GetMapping("/{partyId}/history")
    public List<PaymentHistoryResponse> history(@PathVariable Long partyId) {
        return service.history(partyId);
    }

    @DeleteMapping("/{partyId}")
    public ResponseEntity<Void> delete(@PathVariable Long partyId) {
        service.delete(partyId);
        return ResponseEntity.noContent().build();
    }
}
