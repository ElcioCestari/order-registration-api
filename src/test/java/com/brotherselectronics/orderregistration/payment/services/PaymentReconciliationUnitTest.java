package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.ordering.PendingOrder;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.APPROVED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.EXPIRED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The routine's decisions without a database: which orders it looks at, and what it does with each payment. */
class PaymentReconciliationUnitTest {
    private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");

    private final OrderPayments orderPayments = mock(OrderPayments.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OrderFinisher orderFinisher = mock(OrderFinisher.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private PaymentReconciliation reconciliation;

    @BeforeEach
    void setUp() {
        reconciliation = new PaymentReconciliation(orderPayments, payments, orderFinisher,
                Clock.fixed(NOW, ZoneOffset.UTC), registry,
                Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));
        when(orderPayments.findAwaitingPayment(any())).thenReturn(List.of());
    }

    @Test
    void reconcile_looksOnlyAtOrdersPlacedMoreThanTheGraceAgo() {
        reconciliation.reconcile();

        verify(orderPayments).findAwaitingPayment(NOW.minus(Duration.ofMinutes(1)));
    }

    @Test
    void reconcile_whenDecidedLongEnoughAgo_thenFinishesTheOrder() {
        pending("o1", payment("o1", APPROVED, NOW.minusSeconds(120), NOW.minusSeconds(90)));

        reconciliation.reconcile();

        verify(orderFinisher).finish("o1", APPROVED);
    }

    @Test
    void reconcile_whenDecidedWithinTheGrace_thenWaits() {
        pending("o1", payment("o1", REJECTED, NOW.minusSeconds(40), NOW.minusSeconds(30)));

        reconciliation.reconcile();

        verify(orderFinisher, never()).finish(any(), any());
    }

    @Test
    void reconcile_whenProcessingTooLong_thenRejectsAndFinishesTheOrder() {
        pending("o1", payment("o1", PROCESSING, NOW.minusSeconds(360), null));
        when(payments.decide("o1", REJECTED, NOW)).thenReturn(true);

        reconciliation.reconcile();

        verify(orderFinisher).finish("o1", REJECTED);
    }

    @Test
    void reconcile_whenTheGatewayAnsweredFirst_thenDoesNotFinishTheOrder() {
        pending("o1", payment("o1", PROCESSING, NOW.minusSeconds(360), null));
        when(payments.decide("o1", REJECTED, NOW)).thenReturn(false);

        reconciliation.reconcile();

        verify(orderFinisher, never()).finish(any(), any());
    }

    @Test
    void reconcile_whenProcessingWithinFiveMinutes_thenWaits() {
        pending("o1", payment("o1", PROCESSING, NOW.minusSeconds(240), null));

        reconciliation.reconcile();

        verify(payments, never()).decide(any(), any(), any());
        verify(orderFinisher, never()).finish(any(), any());
    }

    @Test
    void reconcile_whenOneOrderFails_thenStillFinishesTheOthers() {
        when(orderPayments.findAwaitingPayment(any())).thenReturn(List.of(
                new PendingOrder("broken", "c1", NOW.minusSeconds(600)),
                new PendingOrder("fine", "c1", NOW.minusSeconds(600))));
        when(payments.findById("broken"))
                .thenReturn(Optional.of(payment("broken", APPROVED, NOW.minusSeconds(120), NOW.minusSeconds(90))));
        when(payments.findById("fine"))
                .thenReturn(Optional.of(payment("fine", REJECTED, NOW.minusSeconds(120), NOW.minusSeconds(90))));
        doThrow(new IllegalStateException("boom")).when(orderFinisher).finish("broken", APPROVED);

        reconciliation.reconcile();

        verify(orderFinisher).finish("fine", REJECTED);
    }

    @Test
    void reconcile_whenNobodyPaidInTheWindow_thenClaimsTheOrderAndExpiresIt() {
        unpaid("o1", NOW.minus(Duration.ofMinutes(16)));
        when(payments.insertIfAbsent(any())).thenReturn(true);

        reconciliation.reconcile();

        ArgumentCaptor<Payment> claim = ArgumentCaptor.forClass(Payment.class);
        verify(payments).insertIfAbsent(claim.capture());
        assertThat(claim.getValue().getOrderId()).isEqualTo("o1");
        assertThat(claim.getValue().getCustomerId()).isEqualTo("c1");
        assertThat(claim.getValue().getStatus()).isEqualTo(EXPIRED);
        assertThat(claim.getValue().getMethod()).isNull();
        assertThat(claim.getValue().getAmount()).isNull();
        verify(orderFinisher).finish("o1", EXPIRED);
    }

    @Test
    void reconcile_whenPaymentClaimedTheOrderFirst_thenDoesNotExpireIt() {
        unpaid("o1", NOW.minus(Duration.ofMinutes(16)));
        when(payments.insertIfAbsent(any())).thenReturn(false);

        reconciliation.reconcile();

        verify(orderFinisher, never()).finish(any(), any());
    }

    @Test
    void reconcile_whenUnpaidButStillInTheWindow_thenWaits() {
        unpaid("o1", NOW.minus(Duration.ofMinutes(14)));

        reconciliation.reconcile();

        verify(payments, never()).insertIfAbsent(any());
        verify(orderFinisher, never()).finish(any(), any());
    }

    /** The routine stopped after claiming the order: the next run finishes expiring it, with no grace. */
    @Test
    void reconcile_whenAlreadyClaimedAsExpired_thenFinishesExpiringIt() {
        pending("o1", payment("o1", EXPIRED, NOW.minusSeconds(5), NOW.minusSeconds(5)));

        reconciliation.reconcile();

        verify(orderFinisher).finish("o1", EXPIRED);
    }

    @Test
    void reconcile_countsWhatItDidAndOnlyThat() {
        unpaid("o1", NOW.minus(Duration.ofMinutes(16)));
        when(payments.insertIfAbsent(any())).thenReturn(true, false);

        reconciliation.reconcile();
        reconciliation.reconcile();

        assertThat(registry.counter("reconciliations", "type", "expired_order").count()).isEqualTo(1);
        assertThat(registry.counter("payments.decided", "result", "expired").count()).isEqualTo(1);
    }

    private void unpaid(String orderId, Instant placedAt) {
        when(orderPayments.findAwaitingPayment(any())).thenReturn(List.of(new PendingOrder(orderId, "c1", placedAt)));
        when(payments.findById(orderId)).thenReturn(Optional.empty());
    }

    private void pending(String orderId, Payment payment) {
        when(orderPayments.findAwaitingPayment(any()))
                .thenReturn(List.of(new PendingOrder(orderId, "c1", NOW.minusSeconds(600))));
        when(payments.findById(orderId)).thenReturn(Optional.of(payment));
    }

    private static Payment payment(String orderId, PaymentStatus status, Instant createdAt, Instant decidedAt) {
        return Payment.builder().orderId(orderId).status(status).createdAt(createdAt).decidedAt(decidedAt).build();
    }
}
