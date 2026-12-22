package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.catalog.ProductSnapshot;
import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderLimits;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderPageRequest;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.BadRequestException;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import com.brotherselectronics.orderregistration.shared.exceptions.UnprocessableEntityException;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.COMPLETED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.IN_PROGRESS;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    /** A key whose request has held it this long without finishing is taken to have stopped, and may be resumed. */
    static final Duration STALE_AFTER = Duration.ofMinutes(1);

    private final OrderRepository orderRepository;
    private final OrderIdempotencyKeyRepository idempotencyKeys;
    private final ProductCatalog productCatalog;
    private final UserDirectory userDirectory;
    private final StockReservations stockReservations;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    /**
     * Places an order for the logged-in customer: prices from the catalog, total computed here, stock reserved.
     * Repeating the request with the same Idempotency-Key answers the order it created instead of placing another.
     *
     * <p>Order of the steps: claim the key (it brings the order id), check the products, reserve the stock, then
     * save the order and mark the key completed. A refused order (unknown product, out of stock) frees the key.
     * If the process stops part way, the key stays IN_PROGRESS; a repeat after {@link #STALE_AFTER} resumes it
     * with the same order id, and since reserving is idempotent per order, no stock is held twice.
     *
     * @throws BadRequestException          a product is unknown or inactive, or a quantity is over the limit
     * @throws ConflictException            a product lacks stock, or a request with this key is still running
     * @throws UnprocessableEntityException the key was already used with other items
     */
    public OrderResponseDTO place(String username, String idempotencyKey, OrderRequestDTO request) {
        String customerId = customerIdOf(username);
        Map<String, Integer> quantities = addUpRepeatedProducts(request.items());

        OrderIdempotencyKey key = claim(customerId, idempotencyKey, hashOf(quantities));
        if (key.getStatus() == COMPLETED) {
            return findPlaced(key.getOrderId());
        }
        try {
            OrderResponseDTO order = placeAs(key.getOrderId(), customerId, quantities);
            idempotencyKeys.complete(key.getId());
            return order;
        } catch (BadRequestException | ConflictException refused) {
            // nothing was created: the key may be used again, e.g. once the stock is back
            idempotencyKeys.deleteById(key.getId());
            throw refused;
        }
    }

    /**
     * The key for this request: a new one (IN_PROGRESS), a COMPLETED one to answer again, or a stopped one this
     * request takes over.
     */
    private OrderIdempotencyKey claim(String customerId, String keyValue, String requestHash) {
        Instant now = clock.instant();
        OrderIdempotencyKey fresh = OrderIdempotencyKey.builder()
                .id(UUID.randomUUID().toString())
                .customerId(customerId)
                .key(keyValue)
                .requestHash(requestHash)
                .orderId(UUID.randomUUID().toString())
                .status(IN_PROGRESS)
                .createdAt(now)
                .lockedAt(now)
                .build();
        if (idempotencyKeys.insertIfAbsent(fresh)) {
            return fresh;
        }

        OrderIdempotencyKey existing = idempotencyKeys.findByCustomerIdAndKey(customerId, keyValue)
                // freed by a refused order between the insert and this read: the client may simply retry
                .orElseThrow(() -> stillRunning(keyValue));
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new UnprocessableEntityException(
                    "Idempotency-Key %s was already used with other items".formatted(keyValue));
        }
        if (existing.getStatus() == COMPLETED
                || idempotencyKeys.takeOver(existing.getId(), now.minus(STALE_AFTER), now)) {
            return existing;
        }
        throw stillRunning(keyValue);
    }

    /** Prices, reserves and saves the order under {@code orderId}; a resumed request may find it already saved. */
    private OrderResponseDTO placeAs(String orderId, String customerId, Map<String, Integer> quantities) {
        Optional<Order> alreadySaved = orderRepository.findById(orderId);
        if (alreadySaved.isPresent()) {
            return OrderResponseDTO.from(alreadySaved.get());
        }
        List<OrderItem> items = priceFromCatalog(quantities);
        List<ReservationItem> toReserve = items.stream()
                .map(item -> new ReservationItem(item.productId(), item.quantity()))
                .toList();
        if (stockReservations.reserve(orderId, toReserve) instanceof ReservationResult.OutOfStock outOfStock) {
            throw new ConflictException("Product %s does not have enough stock".formatted(outOfStock.productId()));
        }

        Order order = Order.place(orderId, customerId, items, clock.instant());
        Order inserted = orderRepository.insert(order);
        meterRegistry.counter("orders.placed").increment();
        log.info("Order {} placed with {} lines, total {}", orderId, items.size(), inserted.getTotal());
        return OrderResponseDTO.from(inserted);
    }

    private OrderResponseDTO findPlaced(String orderId) {
        return orderRepository.findById(orderId)
                .map(OrderResponseDTO::from)
                .orElseThrow(() -> orderNotFound(orderId));
    }

    private static ConflictException stillRunning(String keyValue) {
        return new ConflictException(
                "A request with Idempotency-Key %s is still being processed; try again".formatted(keyValue));
    }

    /**
     * SHA-256 of the items as the order sees them: repeated products added up, sorted by product, so the order of
     * the lines does not matter.
     */
    private static String hashOf(Map<String, Integer> quantities) {
        String canonical = new TreeMap<>(quantities).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("\n"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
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
