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
import java.util.List;

import static org.springframework.http.ResponseEntity.ok;

/** Placing is for the CUSTOMER, reading for the ADMIN (see SecurityConfig); orders are never edited. */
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

    @GetMapping
    public ResponseEntity<List<OrderResponseDTO>> findAll() {
        return ok(service.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponseDTO> findById(@PathVariable("id") String id) {
        return ok(service.findById(id));
    }
}
