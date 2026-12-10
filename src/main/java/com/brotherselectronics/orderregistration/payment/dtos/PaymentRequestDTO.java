package com.brotherselectronics.orderregistration.payment.dtos;

import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Everything a customer sends to pay an order. Any other field (amount, status, result) is ignored: the amount
 * is the order total and the result comes from the gateway.
 */
public record PaymentRequestDTO(@NotBlank String orderId, @NotNull PaymentMethod method) {
}
