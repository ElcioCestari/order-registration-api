package com.brotherselectronics.orderregistration.payment.controllers.docs;

import com.brotherselectronics.orderregistration.payment.dtos.PaymentRequestDTO;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.security.Principal;

@Tag(name = "Payment")
public interface PaymentControllerSwagger {

    @PostMapping
    @Operation(summary = "Pay one of my orders (CUSTOMER)",
            description = "Send the order id and the method (PIX, CREDIT_CARD or DEBIT_CARD). The amount is the "
                    + "order total; the result comes from the payment simulator. 201 with APPROVED (order "
                    + "CONFIRMED) or REJECTED (order PAYMENT_FAILED, stock released). 404: unknown order or another "
                    + "customer's. 409: the order does not wait for payment or already has a payment (one attempt "
                    + "per order).")
    ResponseEntity<PaymentResponseDTO> pay(@Parameter(hidden = true) Principal principal,
                                           @Valid @RequestBody PaymentRequestDTO request);

    @GetMapping("/{orderId}")
    @Operation(summary = "The payment of one of my orders (CUSTOMER)",
            description = "404 for an order without payment, an unknown order and another customer's alike.")
    ResponseEntity<PaymentResponseDTO> findMine(@Parameter(hidden = true) Principal principal,
                                                @PathVariable("orderId") String orderId);
}
