package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.ordering.OrderToPay;
import com.brotherselectronics.orderregistration.ordering.PendingOrder;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.EXPIRED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.PAYMENT_FAILED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.PENDING_PAYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against a real MongoDB (Testcontainers): the stock and the order status move with conditional updates. */
@SpringBootTest
class OrderPaymentServiceTest {

    private static final BigDecimal UNIT_PRICE = new BigDecimal("50.00");

    @Autowired
    private OrderPaymentService service;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private StockReservations stockReservations;
    @Autowired
    private InventoryRepository inventory;
    @Autowired
    private StockReservationRepository reservations;

    @BeforeEach
    void setUp() {
        orders.deleteAll();
        inventory.deleteAll();
        reservations.deleteAll();
    }

    @Test
    void findCustomerOrder_whenTheOrderIsTheirs_thenItsTotalAndThatItWaitsForPayment() {
        placeOrder("o1", "customer-1", 2);

        assertThat(service.findCustomerOrder("o1", "customer-1"))
                .contains(new OrderToPay("o1", "customer-1", new BigDecimal("100.00"), true));
    }

    @Test
    void findCustomerOrder_whenTheOrderIsSomeoneElses_thenEmptyLikeAnUnknownId() {
        placeOrder("o1", "customer-1", 2);

        assertThat(service.findCustomerOrder("o1", "customer-2")).isEmpty();
        assertThat(service.findCustomerOrder("unknown", "customer-1")).isEmpty();
    }

    @Test
    void findCustomerOrder_whenTheOrderIsFinished_thenItNoLongerWaitsForPayment() {
        placeOrder("o1", "customer-1", 2);
        service.markPaid("o1");

        assertThat(service.findCustomerOrder("o1", "customer-1").orElseThrow().awaitingPayment()).isFalse();
    }

    @Test
    void findAwaitingPayment_returnsOnlyPendingOrdersPlacedBeforeTheTimeOldestFirst() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        placeOrder("newer", "customer-1", 1, now.minusSeconds(120));
        placeOrder("older", "customer-1", 1, now.minusSeconds(600));
        placeOrder("recent", "customer-1", 1, now.minusSeconds(10));
        placeOrder("paid", "customer-1", 1, now.minusSeconds(600));
        service.markPaid("paid");

        assertThat(service.findAwaitingPayment(now.minusSeconds(60))).containsExactly(
                new PendingOrder("older", "customer-1", now.minusSeconds(600)),
                new PendingOrder("newer", "customer-1", now.minusSeconds(120)));
    }

    @Test
    void markPaid_takesTheUnitsOffTheShelfAndConfirmsTheOrder() {
        placeOrder("o1", "customer-1", 2);

        service.markPaid("o1");

        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 8, 0, 8));
    }

    @Test
    void markPaid_again_thenNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markPaid("o1");

        service.markPaid("o1");

        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 8, 0, 8));
    }

    @Test
    void markPaid_whenThePaymentWasRefused_thenConflictAndNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markPaymentFailed("o1");

        assertThatThrownBy(() -> service.markPaid("o1")).isInstanceOf(ConflictException.class);
        assertThat(statusOf("o1")).isEqualTo(PAYMENT_FAILED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    /** The process died after the stock moved and before the order did: calling again finishes the order. */
    @Test
    void markPaid_whenAnEarlierCallStoppedHalfWay_thenCallingAgainFinishesIt() {
        placeOrder("o1", "customer-1", 2);
        stockReservations.confirm("o1");

        service.markPaid("o1");

        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 8, 0, 8));
    }

    @Test
    void markPaid_whenThereIsNoOrder_thenNotFound() {
        assertThatThrownBy(() -> service.markPaid("unknown")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void markPaymentFailed_givesTheStockBackAndFailsTheOrder() {
        placeOrder("o1", "customer-1", 2);

        service.markPaymentFailed("o1");

        assertThat(statusOf("o1")).isEqualTo(PAYMENT_FAILED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void markPaymentFailed_again_thenNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markPaymentFailed("o1");

        service.markPaymentFailed("o1");

        assertThat(statusOf("o1")).isEqualTo(PAYMENT_FAILED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void markPaymentFailed_whenTheOrderIsPaid_thenConflictAndNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markPaid("o1");

        assertThatThrownBy(() -> service.markPaymentFailed("o1")).isInstanceOf(ConflictException.class);
        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 8, 0, 8));
    }

    @Test
    void markPaymentFailed_whenThereIsNoOrder_thenNotFound() {
        assertThatThrownBy(() -> service.markPaymentFailed("unknown")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void markExpired_givesTheStockBackAndExpiresTheOrder() {
        placeOrder("o1", "customer-1", 2);

        service.markExpired("o1");

        assertThat(statusOf("o1")).isEqualTo(EXPIRED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
        assertThat(service.findCustomerOrder("o1", "customer-1").orElseThrow().awaitingPayment()).isFalse();
    }

    @Test
    void markExpired_again_thenNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markExpired("o1");

        service.markExpired("o1");

        assertThat(statusOf("o1")).isEqualTo(EXPIRED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void markExpired_whenTheOrderIsPaid_thenConflictAndNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markPaid("o1");

        assertThatThrownBy(() -> service.markExpired("o1")).isInstanceOf(ConflictException.class);
        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 8, 0, 8));
    }

    @Test
    void markPaid_whenTheOrderExpired_thenConflictAndNothingChanges() {
        placeOrder("o1", "customer-1", 2);
        service.markExpired("o1");

        assertThatThrownBy(() -> service.markPaid("o1")).isInstanceOf(ConflictException.class);
        assertThat(statusOf("o1")).isEqualTo(EXPIRED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    /** Paid and refused at the same moment: exactly one wins, and the order and the stock both match it. */
    @Test
    void markPaidAndMarkPaymentFailed_whenTheyRace_thenExactlyOneWins() throws Exception {
        for (int round = 0; round < 20; round++) {
            String orderId = "o" + round;
            placeOrder(orderId, "customer-1", 2);
            CountDownLatch start = new CountDownLatch(1);

            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<?> paid = pool.submit(() -> race(start, () -> service.markPaid(orderId)));
                Future<?> refused = pool.submit(() -> race(start, () -> service.markPaymentFailed(orderId)));
                start.countDown();
                paid.get();
                refused.get();
            }

            OrderStatus status = statusOf(orderId);
            InventoryItem expected = status == CONFIRMED
                    ? new InventoryItem("p1", 8, 0, 8)
                    : new InventoryItem("p1", 10, 0, 10);
            assertThat(status).isIn(CONFIRMED, PAYMENT_FAILED);
            assertThat(inventory.findById("p1")).contains(expected);
            setUp();
        }
    }

    @Test
    void transition_movesTheStatusOnlyFromTheExpectedOne() {
        placeOrder("o1", "customer-1", 2);

        assertThat(orders.transition("o1", CONFIRMED, PAYMENT_FAILED)).isFalse();
        assertThat(orders.transition("o1", PENDING_PAYMENT, CONFIRMED)).isTrue();
        assertThat(orders.transition("o1", PENDING_PAYMENT, CONFIRMED)).isFalse();
        assertThat(statusOf("o1")).isEqualTo(CONFIRMED);
    }

    /** Runs the call once the race starts; losing it (a ConflictException) is an expected outcome. */
    private static Void race(CountDownLatch start, Runnable call) throws InterruptedException {
        start.await();
        try {
            call.run();
        } catch (ConflictException lostTheRace) {
            // the other call won
        }
        return null;
    }

    /** As placing an order does it: 10 units on the shelf, {@code quantity} of them reserved for the order. */
    private void placeOrder(String orderId, String customerId, int quantity) {
        placeOrder(orderId, customerId, quantity, Instant.now());
    }

    private void placeOrder(String orderId, String customerId, int quantity, Instant placedAt) {
        inventory.setPhysical("p1", 10);
        stockReservations.reserve(orderId, List.of(new ReservationItem("p1", quantity)));
        orders.insert(Order.place(orderId, customerId,
                List.of(OrderItem.of("p1", "Mouse", UNIT_PRICE, quantity)), placedAt));
    }

    private OrderStatus statusOf(String orderId) {
        return orders.findById(orderId).orElseThrow().getStatus();
    }
}
