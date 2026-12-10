package com.brotherselectronics.orderregistration.ordering;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * What the payment may do with an order: read the one it is about to charge, then finish it as paid or as
 * refused. Finishing moves the reserved stock too, and is idempotent, so a retry never moves stock twice.
 */
public interface OrderPayments {

    /**
     * The order only if it belongs to the customer; another customer's order is empty, exactly like an unknown
     * id, so trying ids reveals nothing.
     */
    Optional<OrderToPay> findCustomerOrder(String orderId, String customerId);

    /**
     * Orders still PENDING_PAYMENT that were placed before {@code placedBefore}, oldest first. A payment that
     * stopped half way always leaves its order here, so the reconciliation starts from this short list.
     */
    List<PendingOrder> findAwaitingPayment(Instant placedBefore);

    /**
     * Payment approved: the reserved stock leaves the shelf and the order becomes CONFIRMED. Calling it again
     * changes nothing.
     *
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException no such order
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.ConflictException the payment was
     *         already refused, or the stock is no longer held
     */
    void markPaid(String orderId);

    /**
     * Payment refused: the reserved stock goes back and the order becomes PAYMENT_FAILED. Calling it again
     * changes nothing.
     *
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException no such order
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.ConflictException the order is
     *         already paid
     */
    void markPaymentFailed(String orderId);

    /**
     * Nobody paid within the payment window: the reserved stock goes back and the order becomes EXPIRED. Calling
     * it again changes nothing.
     *
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException no such order
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.ConflictException the order is
     *         already paid or failed
     */
    void markExpired(String orderId);
}
