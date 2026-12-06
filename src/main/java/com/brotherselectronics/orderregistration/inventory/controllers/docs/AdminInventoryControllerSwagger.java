package com.brotherselectronics.orderregistration.inventory.controllers.docs;

import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryUpdateRequestDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Tag(name = "Inventory", description = "ADMIN only; stock of each product")
public interface AdminInventoryControllerSwagger {

    @GetMapping
    @Operation(summary = "Get the stock of several products",
            description = "productIds=a,b,c (1 to 100). One entry per id, in the request order; "
                    + "an id never stocked answers 0/0/0.")
    ResponseEntity<List<InventoryResponseDTO>> findByProductIds(@RequestParam @NotEmpty @Size(max = 100)
                                                               List<String> productIds);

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
