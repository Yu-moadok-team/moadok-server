package com.moadok.server.party;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class PartyDtos {
    private PartyDtos() {}

    /** totalAmount가 null이면 연결된 구독의 금액을 사용합니다. */
    public record PartyRequest(
            @NotNull @Positive Long subscriptionId,
            @NotNull PartyRole role,
            @Positive Long totalAmount,
            @Min(2) @Max(6) int participantCount,
            @NotNull List<@NotBlank @Size(max = 20) String> members
    ) {}

    /** paid는 HOST 파티에만 표시하며 MEMBER 파티에는 null로 내려줍니다. */
    public record MemberResponse(Long id, String name, Boolean paid) {}

    public record PaymentStatusRequest(@NotNull Boolean paid) {}

    public record PaymentHistoryResponse(Long id, Long memberId, String memberName,
                                         boolean previousPaid, boolean paid,
                                         String reason, LocalDateTime changedAt) {}

    public record PartyResponse(
            Long id,
            Long subscriptionId,
            String serviceName,
            PartyRole role,
            long totalAmount,
            int participantCount,
            long perPersonAmount,
            long receivableAmount,
            long payableAmount,
            Long unpaidCount,
            LocalDate periodAnchor,
            List<MemberResponse> members,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
