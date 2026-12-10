package com.brotherselectronics.orderregistration.ordering.controllers.docs;

import com.brotherselectronics.orderregistration.ordering.dtos.OrderPageRequest;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;

@Tag(name = "Order")
public interface OrderControllerSwagger {

    @PostMapping
    @Operation(summary = "Place an order (CUSTOMER)",
            description = "Send only product ids and quantities. The customer is the logged-in user; names, prices "
                    + "and the total come from the server, and the stock is reserved. 400: unknown or inactive "
                    + "product, or limits (1 to 50 items, 1 to 999 units). 409: not enough stock.")
    ResponseEntity<OrderResponseDTO> place(@Parameter(hidden = true) Principal principal,
                                           @Valid @RequestBody OrderRequestDTO request);

    @GetMapping
    @Operation(summary = "My orders, newest first (CUSTOMER)", description = "size 1 to 100.")
    ResponseEntity<Page<OrderResponseDTO>> findMine(@Parameter(hidden = true) Principal principal,
                                                    @RequestParam(defaultValue = "0") @Min(0) int page,
                                                    @RequestParam(defaultValue = "10") @Min(1)
                                                    @Max(OrderPageRequest.MAX_SIZE) int size);

    @GetMapping("/{id}")
    @Operation(summary = "One of my orders (CUSTOMER)",
            description = "404 for an unknown id and for another customer's order alike.")
    ResponseEntity<OrderResponseDTO> findMine(@Parameter(hidden = true) Principal principal,
                                              @PathVariable("id") String id);
}
