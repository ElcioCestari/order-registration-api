package com.brotherselectronics.orderregistration.ordering.dtos;

/** Bounds on what one order may ask for (agreed in step 11). */
public final class OrderLimits {

    /** Lines in one request; repeated products are added up, so distinct products are at most this many. */
    public static final int MAX_ITEMS = 50;
    /** Units of one product, also after a repeated product is added up. */
    public static final int MAX_QUANTITY = 999;
    /** Header that makes POST /orders safe to repeat (step 14). */
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    /** Characters of an Idempotency-Key; a UUID (36) fits. */
    public static final int MAX_IDEMPOTENCY_KEY_LENGTH = 64;

    private OrderLimits() {
    }
}
