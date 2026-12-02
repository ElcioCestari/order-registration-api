package com.brotherselectronics.orderregistration.inventory.controllers.docs;

import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryUpdateRequestDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "Inventory", description = "ADMIN only; stock of each product")
public interface AdminInventoryControllerSwagger {

    @GetMapping("/{productId}")
    @Operation(summary = "Get the stock of a product",
            description = "A product nobody has stocked yet answers 0 physical, 0 reserved, 0 available.")
    ResponseEntity<InventoryResponseDTO> findByProductId(@PathVariable String productId);

    @PatchMapping("/{productId}")
    @Operation(summary = "Set the physical quantity of a product",
            description = "409 when the new quantity is below what is reserved for orders.")
    ResponseEntity<InventoryResponseDTO> setPhysical(@PathVariable String productId,
                                                     @Valid @RequestBody InventoryUpdateRequestDTO dto);
}
