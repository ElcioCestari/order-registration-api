package com.brotherselectronics.orderregistration.payment.controllers;

import com.brotherselectronics.orderregistration.payment.controllers.docs.PaymentControllerSwagger;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentRequestDTO;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentResponseDTO;
import com.brotherselectronics.orderregistration.payment.services.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.security.Principal;

/**
 * The customer's side of payments: pay an own order, read its payment (see SecurityConfig). Any payment is read
 * under /admin/payments. Parameter rules live on the Swagger interface.
 */
@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController implements PaymentControllerSwagger {

    private final PaymentService service;

    @PostMapping
    public ResponseEntity<PaymentResponseDTO> pay(Principal principal, @RequestBody PaymentRequestDTO request) {
        PaymentResponseDTO payment = service.pay(principal.getName(), request);
        return ResponseEntity.created(URI.create("/payments/" + payment.orderId())).body(payment);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<PaymentResponseDTO> findMine(Principal principal,
                                                       @PathVariable("orderId") String orderId) {
        return ResponseEntity.ok(service.findMine(principal.getName(), orderId));
    }
}
