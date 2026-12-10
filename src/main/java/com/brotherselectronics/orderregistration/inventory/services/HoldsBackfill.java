package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;

/**
 * One-off migration for step 16: stock documents written before they recorded their holds count the units of
 * every RESERVED reservation in {@code reserved} but do not say which order holds them, so giving them back or
 * consuming them would find nothing. This records those holds from the reservations, without moving any quantity.
 *
 * <p>Idempotent: an order already recorded on a product is skipped, so it is safe on every start. It runs once the
 * beans are ready and before the web server and the scheduled routines start, so no request races with it.
 * It can be removed once every environment has started with it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class HoldsBackfill implements SmartInitializingSingleton {

    private final StockReservationRepository reservations;
    private final InventoryRepository inventory;

    @Override
    public void afterSingletonsInstantiated() {
        List<StockReservation> held = reservations.findByStatus(RESERVED);
        held.forEach(reservation -> reservation.getLines().forEach(line ->
                inventory.recordHold(line.productId(), reservation.getOrderId(), line.quantity())));
        if (!held.isEmpty()) {
            log.info("Checked the holds of {} reservations still waiting for payment", held.size());
        }
    }
}
