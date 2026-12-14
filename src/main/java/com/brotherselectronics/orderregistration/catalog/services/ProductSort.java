package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.shared.exceptions.BadRequestException;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Reads the {@code sort} parameter: fields separated by commas, each one optionally followed by its direction,
 * as in {@code unitPurchaseSale,desc} or {@code category,name}.
 */
final class ProductSort {

    /** No cost price: sorting by it would tell a customer which products cost the store more (D3). */
    static final Set<String> CATALOG_FIELDS = Set.of("name", "category", "unitPurchaseSale");
    static final Set<String> ADMIN_FIELDS =
            Set.of("name", "category", "unitPurchaseSale", "unitPurchasePrice", "status");

    private ProductSort() {
    }

    /** Refuses a field that is not allowed with a {@link BadRequestException}, instead of ignoring it. */
    static Sort parse(Set<String> allowed, String... sort) {
        List<Sort.Order> orders = new ArrayList<>();
        // Spring splits "name,desc" into two values, but leaves the commas when the parameter is repeated
        for (String part : String.join(",", sort).split(",")) {
            String word = part.trim();
            var direction = Sort.Direction.fromOptionalString(word);
            if (direction.isPresent() && !orders.isEmpty()) {
                orders.add(orders.removeLast().with(direction.get()));
            } else if (allowed.contains(word)) {
                orders.add(Sort.Order.asc(word));
            } else {
                throw new BadRequestException("Cannot sort by '%s'".formatted(word));
            }
        }
        return Sort.by(orders);
    }
}
