package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Against a real MongoDB; each test uses fresh customer ids so other tests' orders don't interfere. */
@SpringBootTest
@WithMockUser(authorities = {"ADMIN"})
class AdminOrderControllerTest {
    private static final String PATH = "/admin/orders";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private OrderRepository orders;
    private MockMvc mockMvc;
    private String ana;
    private String bia;
    private Order anaOld;
    private Order anaNew;
    private Order biaConfirmed;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        ana = "ana-" + UUID.randomUUID();
        bia = "bia-" + UUID.randomUUID();
        anaOld = save(ana, "2026-12-01T10:00:00Z", OrderStatus.PENDING_PAYMENT);
        anaNew = save(ana, "2026-12-02T10:00:00Z", OrderStatus.CONFIRMED);
        biaConfirmed = save(bia, "2026-12-03T10:00:00Z", OrderStatus.CONFIRMED);
    }

    @Test
    void findAll_byCustomer_returnsOnlyTheirOrdersNewestFirst() throws Exception {
        mockMvc.perform(get(PATH).param("customerId", ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(anaNew.getId()))
                .andExpect(jsonPath("$.content[1].id").value(anaOld.getId()));
    }

    @Test
    void findAll_byStatusAndCustomer_combinesTheFilters() throws Exception {
        mockMvc.perform(get(PATH).param("customerId", ana).param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(anaNew.getId()));
    }

    @Test
    void findAll_byStatus_returnsOnlyThatStatus() throws Exception {
        mockMvc.perform(get(PATH).param("status", "CONFIRMED").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("CONFIRMED"))))
                .andExpect(jsonPath("$.content[*].id", hasItem(biaConfirmed.getId())));
    }

    @Test
    void findAll_pages() throws Exception {
        mockMvc.perform(get(PATH).param("customerId", ana).param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(anaOld.getId()));
    }

    @Test
    void findAll_whenParametersAreInvalid_thenBadRequest() throws Exception {
        mockMvc.perform(get(PATH).param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get(PATH).param("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get(PATH).param("page", "-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get(PATH).param("status", "SHIPPED")).andExpect(status().isBadRequest());
    }

    @Test
    void findById_anyCustomersOrder() throws Exception {
        mockMvc.perform(get(PATH + "/" + biaConfirmed.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(bia));
        mockMvc.perform(get(PATH + "/does-not-exist")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void customer_isForbidden() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isForbidden());
        mockMvc.perform(get(PATH + "/" + anaOld.getId())).andExpect(status().isForbidden());
    }

    private Order save(String customerId, String createdAt, OrderStatus status) {
        Order order = Order.place(UUID.randomUUID().toString(), customerId,
                List.of(OrderItem.of("p1", "Mouse", new BigDecimal("10.00"), 1)), Instant.parse(createdAt));
        // payment (step 13) is what moves the status; tests set it directly
        ReflectionTestUtils.setField(order, "status", status);
        return orders.save(order);
    }
}
