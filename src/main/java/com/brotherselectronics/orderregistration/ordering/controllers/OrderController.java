package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.orderregistration.ordering.controllers.docs.OrderControllerSwagger;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderLimits;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;

/**
 * The customer's side of orders: place one, read their own (see SecurityConfig). Every order is read under
 * /admin/orders. Parameter rules live on the Swagger interface.
 */
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController implements OrderControllerSwagger {

    private final OrderService service;

    @PostMapping
    public ResponseEntity<OrderResponseDTO> place(Principal principal,
                                                  @RequestHeader(OrderLimits.IDEMPOTENCY_KEY) String idempotencyKey,
                                                  @RequestBody OrderRequestDTO request) {
        OrderResponseDTO order = service.place(principal.getName(), idempotencyKey, request);
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(order);
    }

    @GetMapping
    public ResponseEntity<Page<OrderResponseDTO>> findMine(Principal principal,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(service.findMine(principal.getName(), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponseDTO> findMine(Principal principal, @PathVariable("id") String id) {
        return ResponseEntity.ok(service.findMine(principal.getName(), id));
    }
}
