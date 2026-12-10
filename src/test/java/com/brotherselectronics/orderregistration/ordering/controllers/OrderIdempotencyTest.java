package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.COMPLETED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.IN_PROGRESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Step 14: POST /orders with an Idempotency-Key, end to end through the real modules and a real MongoDB. */
@SpringBootTest
class OrderIdempotencyTest {
    private static final String PATH = "/orders";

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
    private OrderRepository orders;
    @Autowired
    private OrderIdempotencyKeyRepository keys;
    @Autowired
    private OrderService service;
    @Autowired
    private MongoTemplate mongoTemplate;
    private MockMvc mockMvc;
    private SystemUser customer;
    private Product mouse;
    private String twoMice;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        customer = saveCustomer("buyer-");
        mouse = new ProductFaker().getEntity();
        mouse.setName("Mouse");
        mouse.setUnitPurchaseSale(new BigDecimal("25.90"));
        mouse = products.save(mouse);
        inventory.setPhysical(mouse.getId(), 5);
        twoMice = """
                {"items":[{"productId":"%s","quantity":2}]}""".formatted(mouse.getId());
    }

    @Test
    void place_withoutTheKey_thenBadRequestAndNothingIsReserved() throws Exception {
        mockMvc.perform(post(PATH).with(as(customer)).contentType(APPLICATION_JSON).content(twoMice))
                .andExpect(status().isBadRequest());

        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "12345678901234567890123456789012345678901234567890123456789012345"})
    void place_whenTheKeyIsBlankOrLongerThan64_thenBadRequest(String key) throws Exception {
        place(customer, key, twoMice).andExpect(status().isBadRequest());

        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void place_again_withTheSameKeyAndItems_thenTheSameOrderAndTheStockReservedOnce() throws Exception {
        String key = UUID.randomUUID().toString();
        String first = idOf(place(customer, key, twoMice).andExpect(status().isCreated()));

        place(customer, key, twoMice)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/orders/" + first))
                .andExpect(jsonPath("$.id").value(first))
                .andExpect(jsonPath("$.total").value(51.80));

        assertThat(ordersOf(customer)).isEqualTo(1);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    @Test
    void place_again_withTheSameItemsInOtherLines_thenTheSameOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        String first = idOf(place(customer, key, twoMice).andExpect(status().isCreated()));

        place(customer, key, """
                {"items":[{"productId":"%1$s","quantity":1},{"productId":"%1$s","quantity":1}]}"""
                .formatted(mouse.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(first));
    }

    @Test
    void place_again_withTheSameKeyAndOtherItems_thenUnprocessableAndNothingNew() throws Exception {
        String key = UUID.randomUUID().toString();
        place(customer, key, twoMice).andExpect(status().isCreated());

        place(customer, key, """
                {"items":[{"productId":"%s","quantity":3}]}""".formatted(mouse.getId()))
                .andExpect(status().is(422));

        assertThat(ordersOf(customer)).isEqualTo(1);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    @Test
    void place_withTheKeyOfAnotherCustomer_thenTheirOwnOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        SystemUser other = saveCustomer("other-");
        String first = idOf(place(customer, key, twoMice).andExpect(status().isCreated()));

        String second = idOf(place(other, key, twoMice).andExpect(status().isCreated()));

        assertThat(second).isNotEqualTo(first);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 4, 1));
    }

    @Test
    void place_whenTheFirstRequestWasRefused_thenTheKeyIsFreeToRetry() throws Exception {
        String key = UUID.randomUUID().toString();
        inventory.setPhysical(mouse.getId(), 1);
        place(customer, key, twoMice).andExpect(status().isConflict());
        assertThat(keys.findByCustomerIdAndKey(customer.getId(), key)).isEmpty();

        inventory.setPhysical(mouse.getId(), 5);
        place(customer, key, twoMice).andExpect(status().isCreated());

        assertThat(ordersOf(customer)).isEqualTo(1);
        assertThat(keys.findByCustomerIdAndKey(customer.getId(), key).orElseThrow().getStatus()).isEqualTo(COMPLETED);
    }

    @Test
    void place_whileTheFirstRequestIsStillRunning_thenConflict() throws Exception {
        String running = UUID.randomUUID().toString();
        keys.insert(inProgressKey(running, UUID.randomUUID().toString(), Instant.now()));

        place(customer, running, twoMice).andExpect(status().isConflict());

        assertThat(ordersOf(customer)).isEqualTo(0);
    }

    /** The first request reserved the stock and then the process died: a repeat finishes the very same order. */
    @Test
    void place_whenTheFirstRequestStopped_thenRepeatingResumesItWithoutReservingTwice() throws Exception {
        String stopped = UUID.randomUUID().toString();
        String orderId = UUID.randomUUID().toString();
        keys.insert(inProgressKey(stopped, orderId, Instant.now().minus(Duration.ofMinutes(2))));
        stockReservations.reserve(orderId, List.of(new ReservationItem(mouse.getId(), 2)));
        // 7 units: 2 held by the sample order of inProgressKey, 2 by the stopped request
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 7, 4, 3));

        place(customer, stopped, twoMice)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orderId));

        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 7, 4, 3));
        assertThat(orders.findById(orderId)).isPresent();
        assertThat(keys.findByCustomerIdAndKey(customer.getId(), stopped).orElseThrow().getStatus())
                .isEqualTo(COMPLETED);
    }

    /** The spec's evidence: repeating the request with the same key does not duplicate the order. */
    @Test
    void place_whenManyRequestsWithTheSameKeyRace_thenOneOrderAndOneReservation() throws Exception {
        String key = UUID.randomUUID().toString();
        OrderRequestDTO request = new OrderRequestDTO(List.of(new OrderItemRequestDTO(mouse.getId(), 2)));
        int requests = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<OrderResponseDTO>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return service.place(customer.getUsername(), key, request);
                }));
            }
            start.countDown();

            Set<String> ids = new HashSet<>();
            for (Future<OrderResponseDTO> result : results) {
                try {
                    ids.add(result.get().id());
                } catch (ExecutionException e) {
                    // still running when this one arrived: the client would retry
                    assertThat(e.getCause()).isInstanceOf(ConflictException.class);
                }
            }
            assertThat(ids).hasSize(1);
        }
        assertThat(ordersOf(customer)).isEqualTo(1);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    @Test
    void keysAreUniquePerCustomerAndExpireAfter24Hours() {
        List<IndexInfo> indexes = mongoTemplate.indexOps(OrderIdempotencyKey.class).getIndexInfo();

        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getName()).isEqualTo(OrderIdempotencyKey.CUSTOMER_KEY);
            assertThat(index.isUnique()).isTrue();
        });
        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getName()).isEqualTo(OrderIdempotencyKey.EXPIRES_24H);
            assertThat(index.getExpireAfter()).contains(Duration.ofHours(24));
        });
    }

    /**
     * A key some request holds for two mice, as if it had arrived before this test's request. The hash is taken
     * from a real request, since the service computes it.
     */
    private OrderIdempotencyKey inProgressKey(String key, String orderId, Instant lockedAt) throws Exception {
        String sample = UUID.randomUUID().toString();
        SystemUser sampler = saveCustomer("sampler-");
        place(sampler, sample, twoMice).andExpect(status().isCreated());
        String twoMiceHash = keys.findByCustomerIdAndKey(sampler.getId(), sample).orElseThrow().getRequestHash();
        inventory.setPhysical(mouse.getId(), 5 + 2);
        return OrderIdempotencyKey.builder()
                .id(UUID.randomUUID().toString())
                .customerId(customer.getId())
                .key(key)
                .requestHash(twoMiceHash)
                .orderId(orderId)
                .status(IN_PROGRESS)
                .createdAt(lockedAt)
                .lockedAt(lockedAt)
                .build();
    }

    private ResultActions place(SystemUser who, String key, String body) throws Exception {
        return mockMvc.perform(post(PATH).with(as(who)).header("Idempotency-Key", key)
                .contentType(APPLICATION_JSON).content(body));
    }

    private long ordersOf(SystemUser who) {
        return orders.findByCustomerId(who.getId(), Pageable.unpaged()).getTotalElements();
    }

    private SystemUser saveCustomer(String prefix) {
        return users.save(SystemUser.Factory.customer(prefix + UUID.randomUUID(), "{noop}secret"));
    }

    private static RequestPostProcessor as(SystemUser user) {
        return user(user.getUsername()).authorities(new SimpleGrantedAuthority("CUSTOMER"));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
