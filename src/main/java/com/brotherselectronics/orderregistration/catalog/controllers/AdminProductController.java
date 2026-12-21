package com.brotherselectronics.orderregistration.catalog.controllers;


import com.brotherselectronics.orderregistration.catalog.controllers.docs.AdminProductControllerSwagger;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Set;

import static org.springframework.http.HttpStatus.CREATED;
import static java.util.stream.Collectors.toSet;
import static org.springframework.http.ResponseEntity.ok;
import static org.springframework.http.ResponseEntity.status;

/**
 * Product management, ADMIN only (see SecurityConfig). Responses include the cost price and the status.
 * There is no DELETE: a product is deactivated, never removed, so past orders keep pointing at it.
 */
@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
@Validated
public class AdminProductController implements AdminProductControllerSwagger {
    private final ProductService service;
    private final Validator validator;

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> findById(@PathVariable("id") String id) {
        return ok(service.findById(id));
    }

    @GetMapping()
    public ResponseEntity<Page<ProductResponseDTO>> findAll(@RequestParam(required = false, defaultValue = "10")
                                                            @Valid
                                                            @Min(1) @Max(ProductService.MAX_PAGE_SIZE) int size,
                                                            @RequestParam(required = false, defaultValue = "0")
                                                            @Valid
                                                            @Min(0) int page,
                                                            @RequestParam(required = false) ProductStatus status,
                                                            @RequestParam(required = false, defaultValue = "name")
                                                            @Valid
                                                            @NotNull String[] sort) {
        return ok(service.findAll(page, size, status, sort));
    }

    @GetMapping("all")
    public ResponseEntity<List<ProductResponseDTO>> findAll(@RequestParam(required = false) ProductStatus status) {
        return ok(service.findAll(status));
    }

    @PostMapping
    public ResponseEntity<ProductResponseDTO> save(@Valid @RequestBody ProductRequestDTO dto) {
        return status(CREATED).body(service.save(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> update(@Valid @RequestBody ProductRequestDTO dto,
                                                     @PathVariable String id) {
        return ok(service.update(dto, id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ProductResponseDTO> patchUpdate(@RequestBody ProductRequestDTO dto,
                                                          @PathVariable String id) {
        rejectInvalidFields(dto);
        return ok(service.patch(dto, id));
    }

    @PostMapping("/{id}/deactivate")
    public ResponseEntity<ProductResponseDTO> deactivate(@PathVariable String id) {
        return ok(service.deactivate(id));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<ProductResponseDTO> activate(@PathVariable String id) {
        return ok(service.activate(id));
    }


    /**
     * A patch carries only the fields to change, so the "required" rules do not apply to what is missing;
     * what is present follows the same rules as a full update (limits, decimal places).
     */
    private void rejectInvalidFields(ProductRequestDTO dto) {
        Set<ConstraintViolation<ProductRequestDTO>> violations = validator.validate(dto).stream()
                .filter(violation -> violation.getInvalidValue() != null)
                .collect(toSet());
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }
}
