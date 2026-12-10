package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.catalog.ProductSnapshot;
import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderLimits;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderPageRequest;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.BadRequestException;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductCatalog productCatalog;
    private final UserDirectory userDirectory;
    private final StockReservations stockReservations;
    private final Clock clock;

    /**
     * Places an order for the logged-in customer: prices from the catalog, total computed here, stock reserved.
     *
     * <p>Order of the steps: check the products, reserve the stock, then save the order. Out of stock saves
     * nothing. If saving fails after the reservation, the reservation expires and is released (step 15).
     *
     * @throws BadRequestException a product is unknown or inactive, or a quantity is over the limit
     * @throws ConflictException   a product lacks stock
     */
    public OrderResponseDTO place(String username, OrderRequestDTO request) {
        String customerId = customerIdOf(username);
        Map<String, Integer> quantities = addUpRepeatedProducts(request.items());
        List<OrderItem> items = priceFromCatalog(quantities);

        String orderId = UUID.randomUUID().toString();
        List<ReservationItem> toReserve = items.stream()
                .map(item -> new ReservationItem(item.productId(), item.quantity()))
                .toList();
        if (stockReservations.reserve(orderId, toReserve) instanceof ReservationResult.OutOfStock outOfStock) {
            throw new ConflictException("Product %s does not have enough stock".formatted(outOfStock.productId()));
        }

        Order order = Order.place(orderId, customerId, items, clock.instant());
        return OrderResponseDTO.from(orderRepository.insert(order));
    }

    /** CUSTOMER: their own orders, newest first. */
    public Page<OrderResponseDTO> findMine(String username, int page, int size) {
        return orderRepository.findByCustomerId(customerIdOf(username), OrderPageRequest.newestFirst(page, size))
                .map(OrderResponseDTO::from);
    }

    /**
     * CUSTOMER: one of their own orders. Another customer's order answers exactly like an unknown id (404), so
     * trying ids reveals nothing about which orders exist.
     */
    public OrderResponseDTO findMine(String username, String id) {
        return orderRepository.findByIdAndCustomerId(id, customerIdOf(username))
                .map(OrderResponseDTO::from)
                .orElseThrow(() -> orderNotFound(id));
    }

    /** ADMIN: every order, newest first, optionally filtered by status and/or customer. */
    public Page<OrderResponseDTO> findAll(OrderStatus status, String customerId, int page, int size) {
        return orderRepository.findAll(status, customerId, OrderPageRequest.newestFirst(page, size))
                .map(OrderResponseDTO::from);
    }

    /** ADMIN: any order. */
    public OrderResponseDTO findById(String id) {
        return orderRepository.findById(id)
                .map(OrderResponseDTO::from)
                .orElseThrow(() -> orderNotFound(id));
    }

    private String customerIdOf(String username) {
        return userDirectory.findIdByUsername(username)
                .orElseThrow(() -> new NotFoundException("No user named " + username));
    }

    private static NotFoundException orderNotFound(String id) {
        return new NotFoundException("Order not found with id: " + id);
    }

    /** Same rule as the inventory: a repeated product becomes one line, in the order it first appears. */
    private static Map<String, Integer> addUpRepeatedProducts(List<OrderItemRequestDTO> items) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        items.forEach(item -> quantities.merge(item.productId(), item.quantity(), Integer::sum));
        quantities.forEach((productId, quantity) -> {
            if (quantity > OrderLimits.MAX_QUANTITY) {
                throw new BadRequestException("Product %s: at most %d units per order, asked for %d"
                        .formatted(productId, OrderLimits.MAX_QUANTITY, quantity));
            }
        });
        return quantities;
    }

    /** The name and sale price each item keeps for good; an unknown or inactive product refuses the order. */
    private List<OrderItem> priceFromCatalog(Map<String, Integer> quantities) {
        Map<String, ProductSnapshot> products = productCatalog.findActive(quantities.keySet()).stream()
                .collect(Collectors.toMap(ProductSnapshot::productId, Function.identity()));
        return quantities.entrySet().stream()
                .map(entry -> {
                    ProductSnapshot product = products.get(entry.getKey());
                    if (product == null) {
                        throw new BadRequestException("Product %s not found or inactive".formatted(entry.getKey()));
                    }
                    return OrderItem.of(product.productId(), product.name(), product.unitPrice(), entry.getValue());
                })
                .toList();
    }
}
