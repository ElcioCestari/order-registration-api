package com.brotherselectronics.orderregistration.ordering.controllers.docs;

import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.security.Principal;

@Tag(name = "Order")
public interface OrderControllerSwagger {

    @PostMapping
    @Operation(summary = "Place an order (CUSTOMER)",
            description = "Send only product ids and quantities. The customer is the logged-in user; names, prices "
                    + "and the total come from the server, and the stock is reserved. 400: unknown or inactive "
                    + "product, or limits (1 to 50 items, 1 to 999 units). 409: not enough stock.")
    ResponseEntity<OrderResponseDTO> place(@Parameter(hidden = true) Principal principal,
                                           @RequestBody OrderRequestDTO request);
}
