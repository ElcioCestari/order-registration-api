package com.brotherselectronics.orderregistration.ordering;

import java.math.BigDecimal;

/**
 * What the payment needs to know about an order: whose it is, how much to charge (the total computed when it
 * was placed) and whether it still waits for payment.
 */
public record OrderToPay(String orderId, String customerId, BigDecimal total, boolean awaitingPayment) {
}
