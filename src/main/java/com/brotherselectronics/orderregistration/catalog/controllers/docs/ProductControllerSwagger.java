package com.brotherselectronics.orderregistration.catalog.controllers.docs;

import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import com.brotherselectronics.orderregistration.catalog.dtos.CatalogProductResponseDTO;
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

import static org.springframework.http.HttpStatus.OK;

@Tag(name = "Product catalog", description = "Read-only catalog for every profile; never shows the cost price")
public interface ProductControllerSwagger {

    @GetMapping("/{id}")
    @ResponseStatus(OK)
    @Operation(summary = "Get a catalog product by id")
    ResponseEntity<CatalogProductResponseDTO> findById(@PathVariable("id") String id);

    @GetMapping()
    @ResponseStatus(OK)
    @Operation(summary = "Get catalog products paginated")
    ResponseEntity<Page<CatalogProductResponseDTO>> findAll(@RequestParam(required = false, defaultValue = "10")
                                                            @Valid
                                                            @Min(1)
                                                            @Max(ProductService.MAX_PAGE_SIZE)
                                                            int size,
                                                            @RequestParam(required = false, defaultValue = "0")
                                                            @Valid
                                                            @Min(0)
                                                            int page,
                                                            @RequestParam(required = false, defaultValue = "name")
                                                            @Parameter(description = "name, category, unitPurchaseSale;"
                                                                    + " takes a direction: name,desc")
                                                            @Valid
                                                            @NotNull
                                                            String[] sort);

    @GetMapping("all")
    @ResponseStatus(OK)
    @Operation(summary = "Get all catalog products")
    ResponseEntity<List<CatalogProductResponseDTO>> findAll();
}
