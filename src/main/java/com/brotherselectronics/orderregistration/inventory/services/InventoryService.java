package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads and adjusts the stock of a product; the queries live in {@link InventoryRepository}. */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository repository;
    private final ProductCatalog productCatalog;

    public InventoryResponseDTO findByProductId(String productId) {
        requireProduct(productId);
        InventoryItem item = repository.findById(productId).orElseGet(() -> InventoryItem.empty(productId));
        return InventoryResponseDTO.from(item);
    }

    /**
     * Stock of several products in one call (the admin product list asks for one page at a time). One entry per
     * requested id, in the request order; an id without stock, or without a product, answers 0/0/0.
     */
    public List<InventoryResponseDTO> findByProductIds(List<String> productIds) {
        Map<String, InventoryItem> stocked = repository.findAllById(productIds).stream()
                .collect(Collectors.toMap(InventoryItem::getProductId, Function.identity()));
        return productIds.stream()
                .map(id -> stocked.getOrDefault(id, InventoryItem.empty(id)))
                .map(InventoryResponseDTO::from)
                .toList();
    }

    /** Sets the physical quantity; 409 when it would fall below what is reserved for orders. */
    public InventoryResponseDTO setPhysical(String productId, int physical) {
        requireProduct(productId);
        return repository.setPhysical(productId, physical)
                .map(InventoryResponseDTO::from)
                .orElseThrow(() -> new ConflictException(
                        "Physical quantity %d is below the %s units reserved for orders"
                                .formatted(physical, reservedOf(productId))));
    }

    private String reservedOf(String productId) {
        return repository.findById(productId).map(item -> String.valueOf(item.getReserved())).orElse("?");
    }

    private void requireProduct(String productId) {
        if (!productCatalog.exists(productId)) {
            throw new NotFoundException("Product not found with id: " + productId);
        }
    }
}
