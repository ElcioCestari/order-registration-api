package com.brotherselectronics.orderregistration.ordering.controllers.docs;

import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderPageRequest;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Order management", description = "ADMIN only; every customer's orders")
public interface AdminOrderControllerSwagger {

    @GetMapping
    @Operation(summary = "Get every order, newest first",
            description = "Optional filters: status, customerId. size 1 to 100.")
    ResponseEntity<Page<OrderResponseDTO>> findAll(
            @RequestParam(required = false) @Parameter(description = "PENDING_PAYMENT, CONFIRMED or PAYMENT_FAILED")
            OrderStatus status,
            @RequestParam(required = false) String customerId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(OrderPageRequest.MAX_SIZE) int size);

    @GetMapping("/{id}")
    @Operation(summary = "Get any order by id")
    ResponseEntity<OrderResponseDTO> findById(@PathVariable("id") String id);
}
