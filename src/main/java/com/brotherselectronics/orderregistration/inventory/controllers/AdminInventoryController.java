package com.brotherselectronics.orderregistration.inventory.controllers;

import com.brotherselectronics.orderregistration.inventory.controllers.docs.AdminInventoryControllerSwagger;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryUpdateRequestDTO;
import com.brotherselectronics.orderregistration.inventory.services.InventoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static org.springframework.http.ResponseEntity.ok;

/** Stock management, ADMIN only (see SecurityConfig). */
@RestController
@RequestMapping("/admin/inventory")
@RequiredArgsConstructor
public class AdminInventoryController implements AdminInventoryControllerSwagger {

    /** Larger than any page the product list asks for, small enough to keep the query cheap. */
    static final int MAX_IDS = 100;

    private final InventoryService service;

    @GetMapping
    public ResponseEntity<List<InventoryResponseDTO>> findByProductIds(
            @RequestParam @NotEmpty @Size(max = MAX_IDS) List<String> productIds) {
        return ok(service.findByProductIds(productIds));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<InventoryResponseDTO> findByProductId(@PathVariable String productId) {
        return ok(service.findByProductId(productId));
    }

    @PatchMapping("/{productId}")
    public ResponseEntity<InventoryResponseDTO> setPhysical(@PathVariable String productId,
                                                            @Valid @RequestBody InventoryUpdateRequestDTO dto) {
        return ok(service.setPhysical(productId, dto.physical()));
    }
}
