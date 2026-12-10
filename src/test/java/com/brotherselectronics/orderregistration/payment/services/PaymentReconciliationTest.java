package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentRequestDTO;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway.ChargeResult;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod.PIX;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.APPROVED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Step 15 (15.1 and 15.2) through the real modules and a real MongoDB. Each test leaves an order and its payment as an
 * interrupted request would (timestamps in the past), then runs the routine directly: the schedule is off in
 * the tests.
 */
@SpringBootTest
class PaymentReconciliationTest {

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
    private PaymentReconciliation reconciliation;
    @Autowired
    private MongoTemplate mongoTemplate;
    @MockitoBean
    private PaymentGateway gateway;
    private SystemUser customer;
    private Product mouse;
    private String orderId;

    @BeforeEach
    void setUp() throws Exception {
        when(gateway.charge(any(), any(), any())).thenReturn(ChargeResult.APPROVED);
        customer = users.save(SystemUser.Factory.customer("payer-" + UUID.randomUUID(), "{noop}secret"));
        mouse = new ProductFaker().getEntity();
        mouse.setName("Mouse");
        mouse.setUnitPurchaseSale(new BigDecimal("25.90"));
        mouse = products.save(mouse);
        inventory.setPhysical(mouse.getId(), 5);
        orderId = placeOrderOfTwoMice();
        placedAgo(Duration.ofMinutes(10));
    }

    @Test
    void reconcile_whenApprovedButTheOrderWasNotFinished_thenConfirmsIt() {
        payments.insert(decided(APPROVED, ago(Duration.ofMinutes(2))));

        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 3, 0, 3));
    }

    @Test
    void reconcile_whenRejectedButTheOrderWasNotFinished_thenFailsItAndGivesTheStockBack() {
        payments.insert(decided(REJECTED, ago(Duration.ofMinutes(2))));

        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    /** The request that decided it may still be finishing the order: the routine gives it a minute. */
    @Test
    void reconcile_whenDecidedJustNow_thenLeavesItToTheRequest() {
        payments.insert(decided(APPROVED, ago(Duration.ofSeconds(10))));

        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
    }

    @Test
    void reconcile_whenTheGatewayNeverAnswered_thenRejectsAndGivesTheStockBack() {
        payments.insert(processingSince(ago(Duration.ofMinutes(6))));

        reconciliation.reconcile();

        Payment payment = payment();
        assertThat(payment.getStatus()).isEqualTo(REJECTED);
        assertThat(payment.getDecidedAt()).isNotNull();
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
    }

    @Test
    void reconcile_whenTheGatewayIsStillWithinFiveMinutes_thenWaits() {
        payments.insert(processingSince(ago(Duration.ofMinutes(1))));

        reconciliation.reconcile();

        assertThat(payment().getStatus()).isEqualTo(PROCESSING);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    /** setUp placed the order 10 minutes ago: still inside the 15-minute payment window. */
    @Test
    void reconcile_whenUnpaidButStillInTheWindow_thenLeavesIt() {
        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 2, 3));
        assertThat(payments.findById(orderId)).isEmpty();
    }

    @Test
    void reconcile_whenNobodyPaidIn15Minutes_thenExpiresTheOrderAndGivesTheStockBack() {
        placedAgo(Duration.ofMinutes(16));

        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.EXPIRED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
        Payment claim = payment();
        assertThat(claim.getStatus()).isEqualTo(PaymentStatus.EXPIRED);
        assertThat(claim.getCustomerId()).isEqualTo(customer.getId());
        assertThat(claim.getMethod()).isNull();
        assertThat(claim.getAmount()).isNull();
    }

    @Test
    void pay_afterTheOrderExpired_thenConflictAndNothingIsCharged() {
        placedAgo(Duration.ofMinutes(16));
        reconciliation.reconcile();

        assertThatThrownBy(() -> service.pay(customer.getUsername(), new PaymentRequestDTO(orderId, PIX)))
                .isInstanceOf(ConflictException.class);

        verify(gateway, never()).charge(any(), any(), any());
        assertThat(orderStatus()).isEqualTo(OrderStatus.EXPIRED);
    }

    /**
     * The customer pays at the very moment the window closes. Whoever writes the payment document first wins,
     * and the order, the payment and the stock always agree with the winner.
     */
    @RepeatedTest(10)
    void expireAndPay_whenTheyRace_thenExactlyOneWins() throws Exception {
        placedAgo(Duration.ofMinutes(16));
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<?> routine = pool.submit(() -> {
                start.await();
                reconciliation.reconcile();
                return null;
            });
            Future<?> pay = pool.submit(() -> {
                start.await();
                return service.pay(customer.getUsername(), new PaymentRequestDTO(orderId, PIX));
            });
            start.countDown();
            routine.get();
            try {
                pay.get();
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(ConflictException.class);
            }
        }

        if (payment().getStatus() == APPROVED) {
            assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
            assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 3, 0, 3));
        } else {
            assertThat(payment().getStatus()).isEqualTo(PaymentStatus.EXPIRED);
            assertThat(orderStatus()).isEqualTo(OrderStatus.EXPIRED);
            assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 5, 0, 5));
            verify(gateway, never()).charge(any(), any(), any());
        }
    }

    @Test
    void reconcile_again_thenChangesNothing() {
        payments.insert(decided(APPROVED, ago(Duration.ofMinutes(2))));
        reconciliation.reconcile();

        reconciliation.reconcile();

        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(inventory.findById(mouse.getId())).contains(new InventoryItem(mouse.getId(), 3, 0, 3));
        assertThat(payment().getStatus()).isEqualTo(APPROVED);
    }

    /** The gateway answered after the routine had already rejected the payment: the routine's decision stands. */
    @Test
    void pay_whenTheRoutineRejectedItWhileTheGatewayWasSlow_thenConflictAndNotConfirmed() {
        when(gateway.charge(any(), any(), any())).thenAnswer(invocation -> {
            payments.decide(orderId, REJECTED, Instant.now());
            return ChargeResult.APPROVED;
        });

        assertThatThrownBy(() -> service.pay(customer.getUsername(), new PaymentRequestDTO(orderId, PIX)))
                .isInstanceOf(ConflictException.class);

        assertThat(payment().getStatus()).isEqualTo(REJECTED);
        assertThat(orderStatus()).isNotEqualTo(OrderStatus.CONFIRMED);
    }

    private Payment decided(PaymentStatus status, Instant decidedAt) {
        Payment payment = processingSince(decidedAt.minusSeconds(1));
        payment.setStatus(status);
        payment.setDecidedAt(decidedAt);
        return payment;
    }

    private Payment processingSince(Instant createdAt) {
        return Payment.builder()
                .orderId(orderId)
                .customerId(customer.getId())
                .method(PIX)
                .amount(new BigDecimal("51.80"))
                .status(PROCESSING)
                .createdAt(createdAt)
                .build();
    }

    private static Instant ago(Duration duration) {
        return Instant.now().minus(duration);
    }

    /** The routine looks only at orders older than a minute; the test's order is moved back in time. */
    private void placedAgo(Duration duration) {
        mongoTemplate.updateFirst(query(where("_id").is(orderId)),
                Update.update(Order.Fields.createdAt, ago(duration)), Order.class);
    }

    private Payment payment() {
        return payments.findById(orderId).orElseThrow();
    }

    private OrderStatus orderStatus() {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    /** Places an order of 2 mice (51.80) through the API, as the customer would. */
    private String placeOrderOfTwoMice() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String body = mockMvc.perform(post("/orders")
                        .with(user(customer.getUsername()).authorities(new SimpleGrantedAuthority("CUSTOMER")))
                        .header("Idempotency-Key", UUID.randomUUID().toString()).contentType(APPLICATION_JSON)
                        .content("""
                                {"items":[{"productId":"%s","quantity":2}]}""".formatted(mouse.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
