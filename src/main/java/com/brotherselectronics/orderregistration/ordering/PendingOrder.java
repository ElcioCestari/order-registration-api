package com.brotherselectronics.orderregistration.ordering;

import java.time.Instant;

/** An order still waiting for payment, and when it was placed: what the reconciliation compares with payments. */
public record PendingOrder(String orderId, Instant placedAt) {
}
