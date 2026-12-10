package com.brotherselectronics.orderregistration.payment.dtos;

import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponseDTO(String orderId, PaymentMethod method, BigDecimal amount, PaymentStatus status,
                                 Instant createdAt) {

    public static PaymentResponseDTO from(Payment payment) {
        return new PaymentResponseDTO(payment.getOrderId(), payment.getMethod(), payment.getAmount(),
                payment.getStatus(), payment.getCreatedAt());
    }
}
