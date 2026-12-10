package com.brotherselectronics.orderregistration.ordering.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * An Idempotency-Key a customer sent with POST /orders, tied to the order it creates. The unique
 * (customerId, key) index lets only the first request with a key through; MongoDB deletes the key 24 hours after
 * it was created (TTL index), and the key can then be used again.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("OrderIdempotencyKeys")
@FieldNameConstants
@CompoundIndex(name = OrderIdempotencyKey.CUSTOMER_KEY, unique = true,
        def = "{'" + OrderIdempotencyKey.Fields.customerId + "': 1, '" + OrderIdempotencyKey.Fields.key + "': 1}")
public class OrderIdempotencyKey {

    public static final String CUSTOMER_KEY = "customer_key";
    public static final String EXPIRES_24H = "expires_24h";
    public static final String ORDER_ID = "order_id";

    @Id
    private String id;
    private String customerId;
    private String key;
    /** SHA-256 of the items, so the same key with other items can be told apart. */
    private String requestHash;
    /**
     * Chosen with the key, so resuming an interrupted request places the very same order. Indexed for the
     * reconciliation, which finds the key of a reservation left without an order.
     */
    @Indexed(name = ORDER_ID)
    private String orderId;
    private Status status;
    @Indexed(name = EXPIRES_24H, expireAfter = "24h")
    private Instant createdAt;
    /** When the request holding the key started (or resumed) placing the order. */
    private Instant lockedAt;

    public enum Status {
        /** A request is placing the order. */
        IN_PROGRESS,
        /** The order exists; repeating the request answers it. */
        COMPLETED
    }
}
