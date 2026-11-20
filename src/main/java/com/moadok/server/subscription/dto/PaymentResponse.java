package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.Payment;
import java.time.LocalDate;

public record PaymentResponse(Long id, LocalDate paymentDate, long amount) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getPaymentDate(), payment.getAmount());
    }
}
