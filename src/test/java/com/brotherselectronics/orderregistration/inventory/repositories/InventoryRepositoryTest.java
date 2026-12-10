package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.configs.MongoConfig;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem.Hold;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** The custom fragment against a real MongoDB: the conditional upsert is what is under test. */
@DataMongoTest
@Import(MongoConfig.class)
class InventoryRepositoryTest {

    @Autowired
    private InventoryRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void setPhysical_whenNoDocument_thenCreatesItWithNothingReserved() {
        assertThat(repository.setPhysical("p1", 7)).contains(new InventoryItem("p1", 7, 0, 7));
        assertThat(repository.findById("p1")).contains(new InventoryItem("p1", 7, 0, 7));
    }

    @Test
    void setPhysical_whenUnitsAreReserved_thenKeepsThemAndRecomputesAvailable() {
        repository.save(new InventoryItem("p1", 5, 2, 3));

        assertThat(repository.setPhysical("p1", 10)).contains(new InventoryItem("p1", 10, 2, 8));
    }

    @Test
    void setPhysical_whenBelowReserved_thenEmptyAndNothingChanges() {
        repository.save(new InventoryItem("p1", 5, 4, 1));

        assertThat(repository.setPhysical("p1", 3)).isEmpty();
        assertThat(repository.findById("p1")).contains(new InventoryItem("p1", 5, 4, 1));
    }

    @Test
    void reserve_whenTheOrderAlreadyHoldsTheUnits_thenStockMovesOnlyOnce() {
        repository.setPhysical("p1", 10);

        assertThat(repository.reserve("p1", "o1", 3)).isTrue();
        assertThat(repository.reserve("p1", "o1", 3)).isTrue();

        InventoryItem item = repository.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 10, 3, 7));
        assertThat(item.getHolds()).containsExactly(new Hold("o1", 3));
    }

    @Test
    void reserve_whenNotEnoughIsAvailable_thenFalseAndNothingIsHeld() {
        repository.setPhysical("p1", 2);

        assertThat(repository.reserve("p1", "o1", 3)).isFalse();

        InventoryItem item = repository.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 2, 0, 2));
        assertThat(item.getHolds()).isEmpty();
    }

    @Test
    void unreserve_givesBackOnlyWhatTheOrderHolds_once() {
        repository.setPhysical("p1", 10);
        repository.reserve("p1", "o1", 3);
        repository.reserve("p1", "o2", 2);

        assertThat(repository.unreserve("p1", "o1", 3)).isTrue();
        assertThat(repository.unreserve("p1", "o1", 3)).isFalse();

        InventoryItem item = repository.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 10, 2, 8));
        assertThat(item.getHolds()).containsExactly(new Hold("o2", 2));
    }

    @Test
    void unreserve_whenTheOrderHoldsNothing_thenFalseAndNothingChanges() {
        repository.setPhysical("p1", 10);
        repository.reserve("p1", "o1", 3);

        assertThat(repository.unreserve("p1", "never-held", 3)).isFalse();

        assertThat(repository.findById("p1")).contains(new InventoryItem("p1", 10, 3, 7));
    }

    @Test
    void consume_takesTheOrdersUnitsOffTheShelf_once() {
        repository.setPhysical("p1", 10);
        repository.reserve("p1", "o1", 3);

        assertThat(repository.consume("p1", "o1", 3)).isTrue();
        assertThat(repository.consume("p1", "o1", 3)).isFalse();

        InventoryItem item = repository.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 7, 0, 7));
        assertThat(item.getHolds()).isEmpty();
    }

    @Test
    void recordHold_recordsTheOrderOnceWithoutMovingStock() {
        repository.save(new InventoryItem("p1", 5, 2, 3));

        repository.recordHold("p1", "o1", 2);
        repository.recordHold("p1", "o1", 2);

        InventoryItem item = repository.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 5, 2, 3));
        assertThat(item.getHolds()).containsExactly(new Hold("o1", 2));
        assertThat(repository.unreserve("p1", "o1", 2)).isTrue();
        assertThat(repository.findById("p1")).contains(new InventoryItem("p1", 5, 0, 5));
    }
}
