package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.configs.MongoConfig;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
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
}
