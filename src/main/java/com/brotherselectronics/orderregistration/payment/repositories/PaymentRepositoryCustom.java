package com.brotherselectronics.orderregistration.payment.repositories;

import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;

import java.time.Instant;

/** Conditional writes; implemented by {@link PaymentRepositoryCustomImpl}. */
public interface PaymentRepositoryCustom {

    /** Inserts the payment unless its order already has one; false means another payment got there first. */
    boolean insertIfAbsent(Payment payment);

    /** Records the gateway's answer on a PROCESSING payment; false when it was not PROCESSING. */
    boolean decide(String orderId, PaymentStatus status, Instant decidedAt);
}
