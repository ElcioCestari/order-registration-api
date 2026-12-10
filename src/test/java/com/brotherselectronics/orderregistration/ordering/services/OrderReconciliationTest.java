package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RELEASED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.IN_PROGRESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Step 15.3 through the real modules and a real MongoDB. Each test leaves a reservation as a request that stopped
 * between reserving and saving the order would, moves its expiry into the past, and runs the routine directly:
 * the schedule is off in the tests.
 */
@SpringBootTest
class OrderReconciliationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ProductRepository products;
    @Autowired
    private UserRepository users;
    @Autowired
    private InventoryRepository inventory;
    @Autowired
    private StockReservations stockReservations;
    @Autowired
    private StockReservationRepository reservations;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private OrderIdempotencyKeyRepository keys;
    @Autowired
    private OrderReconciliation reconciliation;
    @Autowired
    private MongoTemplate mongoTemplate;
    private MockMvc mockMvc;
    private SystemUser customer;
    private Product mouse;
    private String twoMice;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        customer = users.save(SystemUser.Factory.customer("buyer-" + UUID.randomUUID(), "{noop}secret"));
        mouse = new ProductFaker().getEntity();
        mouse.setName("Mouse");
        mouse.setUnitPurchaseSale(new BigDecimal("25.90"));
        mouse = products.save(mouse);
        inventory.setPhysical(mouse.getId(), 5);
        twoMice = """
                {"items":[{"productId":"%s","quantity":2}]}""".formatted(mouse.getId());
    }

    @Test
    void release_whenTheReservationHasNoOrderAndExpired_thenGivesTheStockBack() {
        String orphan = reserveTwoMice();
        expire(orphan);

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orphan)).isEqualTo(RELEASED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void release_again_thenChangesNothing() {
        String orphan = reserveTwoMice();
        expire(orphan);
        reconciliation.releaseOrphanReservations();

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orphan)).isEqualTo(RELEASED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void release_whenTheReservationHasNotExpired_thenWaits() {
        String orphan = reserveTwoMice();

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orphan)).isEqualTo(RESERVED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    /** A saved order is the payment reconciliation's (paid, failed or expired), never this routine's. */
    @Test
    void release_whenTheOrderExists_thenLeavesItsReservation() throws Exception {
        String orderId = placeTwoMice(UUID.randomUUID().toString());
        expire(orderId);

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orderId)).isEqualTo(RESERVED);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    /**
     * The request stopped after reserving; its key still points at the order it chose. The routine releases the
     * stock and deletes the key, so the customer's later repeat starts over as a new order, with stock held once.
     */
    @Test
    void release_whenTheStoppedRequestLeftItsKey_thenReleasesAndRepeatingPlacesNewOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        String orphan = reserveTwoMice();
        keys.insert(keyOf(key, orphan, Instant.now().minus(Duration.ofMinutes(20))));
        expire(orphan);

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orphan)).isEqualTo(RELEASED);
        assertThat(keys.findByCustomerIdAndKey(customer.getId(), key)).isEmpty();

        String placed = placeTwoMice(key);
        assertThat(placed).isNotEqualTo(orphan);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    /** A request holds the key right now: it may still save the order, so the routine leaves it alone. */
    @Test
    void release_whileRequestHoldsTheKey_thenWaits() {
        String key = UUID.randomUUID().toString();
        String orphan = reserveTwoMice();
        keys.insert(keyOf(key, orphan, Instant.now()));
        expire(orphan);

        reconciliation.releaseOrphanReservations();

        assertThat(reservationStatus(orphan)).isEqualTo(RESERVED);
        assertThat(keys.findByCustomerIdAndKey(customer.getId(), key)).isPresent();
    }

    private String reserveTwoMice() {
        String orderId = UUID.randomUUID().toString();
        stockReservations.reserve(orderId, List.of(new ReservationItem(mouse.getId(), 2)));
        return orderId;
    }

    /** Moves the reservation's expiry 1 minute into the past, as if 16 minutes had gone by. */
    private void expire(String orderId) {
        mongoTemplate.updateFirst(query(where("_id").is(orderId)),
                Update.update(StockReservation.Fields.expiresAt, Instant.now().minus(Duration.ofMinutes(1))),
                StockReservation.class);
    }

    private OrderIdempotencyKey keyOf(String key, String orderId, Instant lockedAt) {
        return OrderIdempotencyKey.builder()
                .id(UUID.randomUUID().toString())
                .customerId(customer.getId())
                .key(key)
                .requestHash("any")
                .orderId(orderId)
                .status(IN_PROGRESS)
                .createdAt(lockedAt)
                .lockedAt(lockedAt)
                .build();
    }

    private ReservationStatus reservationStatus(String orderId) {
        return reservations.findById(orderId).orElseThrow().getStatus();
    }

    private String placeTwoMice(String key) throws Exception {
        String body = mockMvc.perform(post("/orders")
                        .with(user(customer.getUsername()).authorities(new SimpleGrantedAuthority("CUSTOMER")))
                        .header("Idempotency-Key", key).contentType(APPLICATION_JSON).content(twoMice))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
