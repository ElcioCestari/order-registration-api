package com.brotherselectronics.orderregistration.payment.controllers;

import com.brotherselectronics.orderregistration.payment.controllers.docs.AdminPaymentControllerSwagger;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentResponseDTO;
import com.brotherselectronics.orderregistration.payment.services.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every customer's payments, ADMIN only (see SecurityConfig). */
@RestController
@RequestMapping("/admin/payments")
@RequiredArgsConstructor
public class AdminPaymentController implements AdminPaymentControllerSwagger {

    private final PaymentService service;

    @GetMapping("/{orderId}")
    public ResponseEntity<PaymentResponseDTO> findByOrderId(@PathVariable("orderId") String orderId) {
        return ResponseEntity.ok(service.findByOrderId(orderId));
    }
}
