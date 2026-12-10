package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End to end through the real modules (catalog, identity, inventory) and a real MongoDB: placing an order is
 * the point where they meet.
 */
@SpringBootTest
class OrderControllerTest {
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
    private StockReservationRepository reservations;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private MongoTemplate mongoTemplate;
    private MockMvc mockMvc;
    private SystemUser customer;
    private Product mouse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        customer = users.save(SystemUser.Factory.customer("buyer-" + UUID.randomUUID(), "{noop}secret"));
        mouse = new ProductFaker().getEntity();
        mouse.setName("Mouse");
        mouse.setUnitPurchaseSale(new BigDecimal("25.90"));
        mouse = products.save(mouse);
        inventory.setPhysical(mouse.getId(), 5);
    }

    @Test
    void place_pricesOnTheServerReservesStockAndWaitsForPayment() throws Exception {
        String id = idOf(placeAsCustomer("""
                {"items":[{"productId":"%s","quantity":2}]}""".formatted(mouse.getId()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/orders/")))
                .andExpect(jsonPath("$.customerId").value(customer.getId()))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.items[0].productName").value("Mouse"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(25.90))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(51.80))
                .andExpect(jsonPath("$.total").value(51.80)));

        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
        assertThat(reservations.findById(id)).isPresent();
        assertThat(orders.findById(id)).isPresent();
    }

    @Test
    void place_ignoresPriceTotalAndUserSentByTheClient() throws Exception {
        placeAsCustomer("""
                {"items":[{"productId":"%s","quantity":1,"unitPrice":0.01}],
                 "total":0.01,"userId":"someone-else","customerId":"someone-else","status":"CONFIRMED"}"""
                .formatted(mouse.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(25.90))
                .andExpect(jsonPath("$.customerId").value(customer.getId()))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void place_addsUpRepeatedProducts() throws Exception {
        placeAsCustomer("""
                {"items":[{"productId":"%1$s","quantity":1},{"productId":"%1$s","quantity":2}]}"""
                .formatted(mouse.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(3));
    }

    @Test
    void place_keepsThePriceOfTheMomentItWasPlaced() throws Exception {
        String id = idOf(placeAsCustomer("""
                {"items":[{"productId":"%s","quantity":1}]}""".formatted(mouse.getId())));
        mouse.setUnitPurchaseSale(new BigDecimal("99.00"));
        products.save(mouse);

        mockMvc.perform(get("/admin/orders/" + id).with(user("admin").authorities(new SimpleGrantedAuthority("ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(25.90));
    }

    @Test
    void place_whenNotEnoughStock_thenConflictAndNothingIsSaved() throws Exception {
        long ordersBefore = orders.count();

        placeAsCustomer("""
                {"items":[{"productId":"%s","quantity":6}]}""".formatted(mouse.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Product %s does not have enough stock".formatted(mouse.getId())));

        assertThat(orders.count()).isEqualTo(ordersBefore);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void place_whenProductIsInactive_thenBadRequestAndNothingIsReserved() throws Exception {
        mouse.deactivate();
        products.save(mouse);

        placeAsCustomer("""
                {"items":[{"productId":"%s","quantity":1}]}""".formatted(mouse.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Product %s not found or inactive".formatted(mouse.getId())));

        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void place_whenProductIsUnknown_thenBadRequest() throws Exception {
        placeAsCustomer("""
                {"items":[{"productId":"unknown","quantity":1}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Product unknown not found or inactive"));
    }

    @Test
    void place_whenRepeatedProductAddsUpOverTheLimit_thenBadRequest() throws Exception {
        placeAsCustomer("""
                {"items":[{"productId":"%1$s","quantity":999},{"productId":"%1$s","quantity":1}]}"""
                .formatted(mouse.getId()))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"items\":[]}", "{\"items\":[{\"productId\":\"p\",\"quantity\":0}]}",
        "{\"items\":[{\"productId\":\"p\",\"quantity\":1000}]}", "{\"items\":[{\"quantity\":1}]}"})
    void place_whenTheRequestBreaksTheLimits_thenBadRequest(String body) throws Exception {
        placeAsCustomer(body).andExpect(status().isBadRequest());
    }

    @Test
    void place_withMoreThan50Lines_thenBadRequest() throws Exception {
        String line = "{\"productId\":\"%s\",\"quantity\":1}".formatted(mouse.getId());
        String body = "{\"items\":[" + String.join(",", Collections.nCopies(51, line)) + "]}";

        placeAsCustomer(body).andExpect(status().isBadRequest());
    }

    @Test
    void place_asAdmin_isForbidden() throws Exception {
        mockMvc.perform(post(PATH).with(user("admin").authorities(new SimpleGrantedAuthority("ADMIN")))
                        .contentType(APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":\"%s\",\"quantity\":1}]}".formatted(mouse.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void findMine_listsOnlyTheCustomersOrdersNewestFirst() throws Exception {
        SystemUser other = users.save(SystemUser.Factory.customer("other-" + UUID.randomUUID(), "{noop}secret"));
        Order older = saveOrder(customer.getId(), "2026-12-01T10:00:00Z");
        Order newer = saveOrder(customer.getId(), "2026-12-02T10:00:00Z");
        saveOrder(other.getId(), "2026-12-03T10:00:00Z");

        mockMvc.perform(get(PATH).with(asCustomer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(newer.getId()))
                .andExpect(jsonPath("$.content[1].id").value(older.getId()))
                .andExpect(jsonPath("$.content[*].customerId", everyItem(is(customer.getId()))));
    }

    @Test
    void findMine_pages() throws Exception {
        saveOrder(customer.getId(), "2026-12-01T10:00:00Z");
        Order newer = saveOrder(customer.getId(), "2026-12-02T10:00:00Z");

        mockMvc.perform(get(PATH).with(asCustomer()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(newer.getId()));
        mockMvc.perform(get(PATH).with(asCustomer()).param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findMine_byId_whenTheOrderIsTheirs_thenOk() throws Exception {
        Order mine = saveOrder(customer.getId(), "2026-12-01T10:00:00Z");

        mockMvc.perform(get(PATH + "/" + mine.getId()).with(asCustomer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(mine.getId()));
    }

    /** Another customer's order answers exactly like an unknown id: trying ids reveals nothing (IDOR). */
    @Test
    void findMine_byId_whenTheOrderIsSomeoneElses_thenNotFoundLikeAnUnknownId() throws Exception {
        SystemUser other = users.save(SystemUser.Factory.customer("other-" + UUID.randomUUID(), "{noop}secret"));
        Order theirs = saveOrder(other.getId(), "2026-12-01T10:00:00Z");

        mockMvc.perform(get(PATH + "/" + theirs.getId()).with(asCustomer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found with id: " + theirs.getId()));
        mockMvc.perform(get(PATH + "/does-not-exist").with(asCustomer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found with id: does-not-exist"));
    }

    @Test
    void findMine_asAdmin_isForbidden() throws Exception {
        mockMvc.perform(get(PATH).with(user("admin").authorities(new SimpleGrantedAuthority("ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void ordersHaveTheIndexThatServesMyOrders() {
        assertThat(mongoTemplate.indexOps(Order.class).getIndexInfo())
                .extracting(IndexInfo::getName)
                .contains(Order.CUSTOMER_NEWEST_FIRST);
    }

    private Order saveOrder(String customerId, String createdAt) {
        return orders.save(Order.place(UUID.randomUUID().toString(), customerId,
                List.of(OrderItem.of(mouse.getId(), "Mouse", new BigDecimal("25.90"), 1)), Instant.parse(createdAt)));
    }

    private ResultActions placeAsCustomer(String body) throws Exception {
        return mockMvc.perform(post(PATH).with(asCustomer()).header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(APPLICATION_JSON).content(body));
    }

    private RequestPostProcessor asCustomer() {
        return user(customer.getUsername()).authorities(new SimpleGrantedAuthority("CUSTOMER"));
    }

    /** The id of the order a request created. */
    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
