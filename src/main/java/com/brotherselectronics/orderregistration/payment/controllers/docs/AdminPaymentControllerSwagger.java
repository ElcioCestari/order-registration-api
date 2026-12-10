package com.brotherselectronics.orderregistration.payment.controllers.docs;

import com.brotherselectronics.orderregistration.payment.dtos.PaymentResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Tag(name = "Payment management", description = "ADMIN only; every customer's payments")
public interface AdminPaymentControllerSwagger {

    @GetMapping("/{orderId}")
    @Operation(summary = "Get the payment of any order", description = "404 when the order has no payment.")
    ResponseEntity<PaymentResponseDTO> findByOrderId(@PathVariable("orderId") String orderId);
}
