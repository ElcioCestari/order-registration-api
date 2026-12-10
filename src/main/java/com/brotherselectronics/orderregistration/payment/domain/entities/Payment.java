package com.brotherselectronics.orderregistration.payment.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * The one payment of an order, keyed by the order id. The unique {@code _id} is what keeps an order from being
 * charged twice: a second attempt cannot create a second document.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("Payments")
@FieldNameConstants
public class Payment {

    @Id
    private String orderId;
    private String customerId;
    private PaymentMethod method;
    /** The order total, taken from the order and never from the request. */
    private BigDecimal amount;
    private PaymentStatus status;
    private Instant createdAt;
    /** When the gateway answered; empty while PROCESSING. */
    private Instant decidedAt;
}
