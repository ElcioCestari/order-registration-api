package com.brotherselectronics.orderregistration.payment.controllers;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentRequestDTO;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway.ChargeResult;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import com.brotherselectronics.orderregistration.payment.services.PaymentService;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.jayway.jsonpath.JsonPath;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod.PIX;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.APPROVED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End to end through the real modules (identity, ordering, inventory) and a real MongoDB. Only the gateway is
 * replaced, so each test chooses whether the charge is approved and can count the charges.
 */
@SpringBootTest
class PaymentControllerTest {
    private static final String PATH = "/payments";
    private static final BigDecimal ORDER_TOTAL = new BigDecimal("51.80");

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ProductRepository products;
    @Autowired
    private UserRepository users;
    @Autowired
    private InventoryRepository inventory;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private PaymentService service;
    @Autowired
    private MeterRegistry meterRegistry;
    @MockitoBean
    private PaymentGateway gateway;
    private MockMvc mockMvc;
    private SystemUser customer;
    private Product mouse;
    private String orderId;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(gateway.charge(any(), any(), any())).thenReturn(ChargeResult.APPROVED);
        customer = users.save(SystemUser.Factory.customer("payer-" + UUID.randomUUID(), "{noop}secret"));
        mouse = new ProductFaker().getEntity();
        mouse.setName("Mouse");
        mouse.setUnitPurchaseSale(new BigDecimal("25.90"));
        mouse = products.save(mouse);
        inventory.setPhysical(mouse.getId(), 5);
        orderId = placeOrderOfTwoMice();
    }

    @Test
    void pay_whenApproved_thenConfirmsTheOrderAndTakesTheUnitsOffTheShelf() throws Exception {
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/payments/" + orderId))
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.method").value("PIX"))
                .andExpect(jsonPath("$.amount").value(51.80))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(gateway).charge(orderId, ORDER_TOTAL, PIX);
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 3, 0, 3));
        Payment saved = payments.findById(orderId).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(APPROVED);
        assertThat(saved.getCustomerId()).isEqualTo(customer.getId());
        assertThat(saved.getDecidedAt()).isNotNull();
    }

    @Test
    void pay_whenApproved_thenCountsThePaymentAndTheFinishedOrder() throws Exception {
        double approved = meterRegistry.counter("payments.decided", "result", "approved").count();
        double confirmed = meterRegistry.counter("orders.finished", "status", "confirmed").count();

        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());

        assertThat(meterRegistry.counter("payments.decided", "result", "approved").count()).isEqualTo(approved + 1);
        assertThat(meterRegistry.counter("orders.finished", "status", "confirmed").count()).isEqualTo(confirmed + 1);
    }

    @Test
    void pay_whenRejected_thenFailsTheOrderAndGivesTheStockBack() throws Exception {
        when(gateway.charge(any(), any(), any())).thenReturn(ChargeResult.REJECTED);

        pay("""
                {"orderId":"%s","method":"CREDIT_CARD"}""".formatted(orderId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
        assertThat(payments.findById(orderId).orElseThrow().getStatus()).isEqualTo(REJECTED);
    }

    @Test
    void pay_chargesTheOrderTotalAndIgnoresAmountAndResultSentByTheClient() throws Exception {
        pay("""
                {"orderId":"%s","method":"PIX","amount":0.01,"status":"APPROVED","result":"APPROVE",
                 "customerId":"someone-else"}""".formatted(orderId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(51.80));

        verify(gateway).charge(orderId, ORDER_TOTAL, PIX);
        assertThat(payments.findById(orderId).orElseThrow().getCustomerId()).isEqualTo(customer.getId());
    }

    @Test
    void pay_again_thenConflictAndChargedOnlyOnce() throws Exception {
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());

        pay("""
                {"orderId":"%s","method":"DEBIT_CARD"}""".formatted(orderId)).andExpect(status().isConflict());

        verify(gateway, times(1)).charge(any(), any(), any());
        assertThat(payments.findById(orderId).orElseThrow().getMethod()).isEqualTo(PIX);
    }

    /** A rejected order is not reprocessed as if it were a new request (OR-10). */
    @Test
    void pay_afterBeingRejected_thenConflictAndTheOrderStaysFailed() throws Exception {
        when(gateway.charge(any(), any(), any())).thenReturn(ChargeResult.REJECTED);
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());
        when(gateway.charge(any(), any(), any())).thenReturn(ChargeResult.APPROVED);

        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isConflict());

        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        verify(gateway, times(1)).charge(any(), any(), any());
    }

    @Test
    void pay_whenTheOrderIsSomeoneElses_thenNotFoundLikeAnUnknownIdAndNothingIsCharged() throws Exception {
        SystemUser other = users.save(SystemUser.Factory.customer("other-" + UUID.randomUUID(), "{noop}secret"));

        mockMvc.perform(post(PATH).with(asCustomer(other)).contentType(APPLICATION_JSON).content("""
                        {"orderId":"%s","method":"PIX"}""".formatted(orderId)))
                .andExpect(status().isNotFound());
        pay("""
                {"orderId":"unknown","method":"PIX"}""").andExpect(status().isNotFound());

        verify(gateway, never()).charge(any(), any(), any());
        assertThat(payments.findById(orderId)).isEmpty();
        assertThat(orderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"orderId\":\"some-order\",\"method\":\"BOLETO\"}",
        "{\"orderId\":\"some-order\"}",
        "{\"method\":\"PIX\"}",
        "{\"orderId\":\"\",\"method\":\"PIX\"}"
    })
    void pay_whenTheRequestIsInvalid_thenBadRequest(String body) throws Exception {
        pay(body).andExpect(status().isBadRequest());

        verify(gateway, never()).charge(any(), any(), any());
    }

    @Test
    void pay_asAdmin_isForbidden() throws Exception {
        mockMvc.perform(post(PATH).with(asAdmin()).contentType(APPLICATION_JSON).content("""
                        {"orderId":"%s","method":"PIX"}""".formatted(orderId)))
                .andExpect(status().isForbidden());
    }

    /** PAY-03: many calls for the same order at the same moment, one charge. */
    @Test
    void pay_whenManyCallsRaceForTheSameOrder_thenItIsChargedOnce() throws Exception {
        int calls = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(calls)) {
            for (int i = 0; i < calls; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return service.pay(customer.getUsername(), new PaymentRequestDTO(orderId, PIX));
                }));
            }
            start.countDown();

            int paid = 0;
            int conflicts = 0;
            for (Future<?> result : results) {
                try {
                    result.get();
                    paid++;
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(ConflictException.class);
                    conflicts++;
                }
            }
            assertThat(paid).isEqualTo(1);
            assertThat(conflicts).isEqualTo(calls - 1);
        }
        verify(gateway, times(1)).charge(any(), any(), any());
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 3, 0, 3));
    }

    @Test
    void findMine_returnsThePaymentOfAnOwnOrder() throws Exception {
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());

        mockMvc.perform(get(PATH + "/" + orderId).with(asCustomer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void findMine_whenThePaymentIsSomeoneElsesOrMissing_thenNotFound() throws Exception {
        mockMvc.perform(get(PATH + "/" + orderId).with(asCustomer(customer)))
                .andExpect(status().isNotFound());
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());
        SystemUser other = users.save(SystemUser.Factory.customer("other-" + UUID.randomUUID(), "{noop}secret"));

        mockMvc.perform(get(PATH + "/" + orderId).with(asCustomer(other)))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminFindByOrderId_returnsAnyPaymentAndNotFoundWithoutOne() throws Exception {
        mockMvc.perform(get("/admin/payments/" + orderId).with(asAdmin()))
                .andExpect(status().isNotFound());
        pay("""
                {"orderId":"%s","method":"PIX"}""".formatted(orderId)).andExpect(status().isCreated());

        mockMvc.perform(get("/admin/payments/" + orderId).with(asAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.amount").value(51.80));
    }

    /** Places an order of 2 mice (51.80) through the API, as the customer would. */
    private String placeOrderOfTwoMice() throws Exception {
        String body = mockMvc.perform(post("/orders").with(asCustomer(customer))
                        .header("Idempotency-Key", UUID.randomUUID().toString()).contentType(APPLICATION_JSON)
                        .content("""
                                {"items":[{"productId":"%s","quantity":2}]}""".formatted(mouse.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private OrderStatus orderStatus() {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    private ResultActions pay(String body) throws Exception {
        return mockMvc.perform(post(PATH).with(asCustomer(customer)).contentType(APPLICATION_JSON).content(body));
    }

    private static RequestPostProcessor asCustomer(SystemUser user) {
        return user(user.getUsername()).authorities(new SimpleGrantedAuthority("CUSTOMER"));
    }

    private static RequestPostProcessor asAdmin() {
        return user("admin").authorities(new SimpleGrantedAuthority("ADMIN"));
    }
}
