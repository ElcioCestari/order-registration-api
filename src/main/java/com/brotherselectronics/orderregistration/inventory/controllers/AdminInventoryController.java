package com.brotherselectronics.orderregistration.inventory.controllers;

import com.brotherselectronics.orderregistration.inventory.controllers.docs.AdminInventoryControllerSwagger;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryUpdateRequestDTO;
import com.brotherselectronics.orderregistration.inventory.services.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static org.springframework.http.ResponseEntity.ok;

/** Stock management, ADMIN only (see SecurityConfig). */
@RestController
@RequestMapping("/admin/inventory")
@RequiredArgsConstructor
public class AdminInventoryController implements AdminInventoryControllerSwagger {

    private final InventoryService service;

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
