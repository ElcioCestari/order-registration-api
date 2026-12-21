package com.brotherselectronics.orderregistration.catalog.controllers;

import com.brotherselectronics.orderregistration.catalog.controllers.docs.ProductControllerSwagger;
import com.brotherselectronics.orderregistration.catalog.dtos.CatalogProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

import static org.springframework.http.ResponseEntity.ok;

/** Read-only product catalog for every profile. Writes live in {@link AdminProductController}. */
@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
@Validated
public class ProductController implements ProductControllerSwagger {
    private final ProductService service;

    @GetMapping("/{id}")
    public ResponseEntity<CatalogProductResponseDTO> findById(@PathVariable("id") String id) {
        return ok(service.findCatalogById(id));
    }

    @GetMapping()
    public ResponseEntity<Page<CatalogProductResponseDTO>> findAll(@RequestParam(required = false, defaultValue = "10")
                                                                   @Valid
                                                                   @Min(1) @Max(ProductService.MAX_PAGE_SIZE) int size,
                                                                   @RequestParam(required = false, defaultValue = "0")
                                                                   @Valid
                                                                   @Min(0) int page,
                                                                   @RequestParam(required = false,
                                                                           defaultValue = "name")
                                                                   @Valid
                                                                   @NotNull String[] sort) {
        return ok(service.findCatalog(page, size, sort));
    }

    @GetMapping("all")
    public ResponseEntity<List<CatalogProductResponseDTO>> findAll() {
        return ok(service.findCatalog());
    }
}
