package com.brotherselectronics.orderregistration.inventory.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * The stock held for one order, keyed by the order id. The unique {@code _id} is what makes a reservation
 * idempotent: a second attempt for the same order cannot create a second document.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document("StockReservations")
@FieldNameConstants
// serves the reconciliation: reservations still held, oldest expiry first (auto-index-creation)
@CompoundIndex(name = StockReservation.STATUS_EXPIRES,
        def = "{'" + StockReservation.Fields.status + "': 1, '" + StockReservation.Fields.expiresAt + "': 1}")
public class StockReservation {

    public static final String STATUS_EXPIRES = "status_expires";

    @Id
    private String orderId;
    private List<Line> lines;
    private ReservationStatus status;
    /** The product that lacked stock, when FAILED. */
    private String failedProductId;
    private Instant createdAt;
    /** Past it, an unpaid reservation may be released (step 15). */
    private Instant expiresAt;

    /** One product of the reservation, quantities of a repeated product already added up. */
    public record Line(String productId, int quantity) {
    }
}
