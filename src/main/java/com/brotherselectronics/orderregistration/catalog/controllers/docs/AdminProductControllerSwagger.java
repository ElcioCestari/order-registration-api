package com.brotherselectronics.orderregistration.catalog.controllers.docs;

import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

import static org.springframework.http.HttpStatus.*;

@Tag(name = "Product management", description = "ADMIN only; responses include the cost price")
public interface AdminProductControllerSwagger {

    @GetMapping("/{id}")
    @ResponseStatus(OK)
    @Operation(summary = "Get a product by id")
    ResponseEntity<ProductResponseDTO> findById(@PathVariable("id") String id);

    @GetMapping()
    @ResponseStatus(OK)
    @Operation(summary = "Get all products paginated")
    ResponseEntity<Page<ProductResponseDTO>> findAll(@RequestParam(required = false, defaultValue = "10")
                                                     @Valid
                                                     @Min(1)
                                                     @Max(ProductService.MAX_PAGE_SIZE)
                                                     int size,
                                                     @RequestParam(required = false, defaultValue = "0")
                                                     @Valid
                                                     @Min(0)
                                                     int page,
                                                     @RequestParam(required = false)
                                                     @Parameter(description = "ACTIVE or INACTIVE; omit for all")
                                                     ProductStatus status,
                                                     @RequestParam(required = false, defaultValue = "name")
                                                     @Parameter(description = "name, category, status, unitPurchaseSale"
                                                             + " or unitPurchasePrice, and name,desc")
                                                     @Valid
                                                     @NotNull
                                                     String[] sort);

    @GetMapping("all")
    @ResponseStatus(OK)
    @Operation(summary = "Get all products")
    ResponseEntity<List<ProductResponseDTO>> findAll(@RequestParam(required = false)
                                                     @Parameter(description = "ACTIVE or INACTIVE; omit for all")
                                                     ProductStatus status);

    @PostMapping
    @ResponseStatus(CREATED)
    @Operation(summary = "Create a product")
    ResponseEntity<ProductResponseDTO> save(@Valid @RequestBody ProductRequestDTO dto);

    @PutMapping("/{id}")
    @ResponseStatus(OK)
    @Operation(summary = "Replace a product")
    ResponseEntity<ProductResponseDTO> update(@Valid @RequestBody ProductRequestDTO dto,
                                              @PathVariable String id);

    @PatchMapping("/{id}")
    @ResponseStatus(OK)
    @Operation(summary = "Update part of a product")
    ResponseEntity<ProductResponseDTO> patchUpdate(@RequestBody ProductRequestDTO dto,
                                                   @PathVariable String id);

    @PostMapping("/{id}/deactivate")
    @ResponseStatus(OK)
    @Operation(summary = "Deactivate a product", description = "Takes it out of the catalog and of new orders. "
            + "Idempotent: deactivating an inactive product changes nothing.")
    ResponseEntity<ProductResponseDTO> deactivate(@PathVariable String id);

    @PostMapping("/{id}/activate")
    @ResponseStatus(OK)
    @Operation(summary = "Activate a product", description = "Puts it back in the catalog. "
            + "Idempotent: activating an active product changes nothing.")
    ResponseEntity<ProductResponseDTO> activate(@PathVariable String id);
}
