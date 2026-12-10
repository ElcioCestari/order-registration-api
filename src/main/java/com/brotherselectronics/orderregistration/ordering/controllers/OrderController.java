package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.orderregistration.ordering.controllers.docs.OrderControllerSwagger;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;

/** The customer's side of orders (see SecurityConfig); every order is read under /admin/orders. */
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController implements OrderControllerSwagger {

    private final OrderService service;

    @PostMapping
    public ResponseEntity<OrderResponseDTO> place(Principal principal, @Valid @RequestBody OrderRequestDTO request) {
        OrderResponseDTO order = service.place(principal.getName(), request);
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(order);
    }
}
