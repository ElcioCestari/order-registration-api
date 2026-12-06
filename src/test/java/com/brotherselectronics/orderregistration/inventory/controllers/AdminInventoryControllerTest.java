package com.brotherselectronics.orderregistration.inventory.controllers;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs against a real MongoDB (Testcontainers): the conditional upsert is the behavior under test. */
@SpringBootTest
@WithMockUser(authorities = {"ADMIN"})
class AdminInventoryControllerTest {
    private static final String PATH = "/admin/inventory/";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private MongoTemplate mongoTemplate;
    private MockMvc mockMvc;
    private String productId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        productId = productRepository.save(new ProductFaker().getEntity()).getId();
    }

    @Test
    void findByProductId_whenNeverStocked_thenEverythingIsZero() throws Exception {
        mockMvc.perform(get(PATH + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(productId))
                .andExpect(jsonPath("$.physical").value(0))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.available").value(0));
    }

    @Test
    void findByProductId_whenProductDoesNotExist_thenNotFound() throws Exception {
        mockMvc.perform(get(PATH + "does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void setPhysical_firstCall_createsTheStock() throws Exception {
        setPhysical(12)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.physical").value(12))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.available").value(12));

        mockMvc.perform(get(PATH + productId))
                .andExpect(jsonPath("$.available").value(12));
    }

    @Test
    void setPhysical_whenUnitsAreReserved_thenAvailableDiscountsThem() throws Exception {
        mongoTemplate.save(new InventoryItem(productId, 5, 2, 3));

        setPhysical(10)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.physical").value(10))
                .andExpect(jsonPath("$.reserved").value(2))
                .andExpect(jsonPath("$.available").value(8));
    }

    @Test
    void setPhysical_whenEqualToReserved_thenNothingIsAvailable() throws Exception {
        mongoTemplate.save(new InventoryItem(productId, 5, 4, 1));

        setPhysical(4)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(0));
    }

    @Test
    void setPhysical_whenBelowReserved_thenConflictAndNothingChanges() throws Exception {
        mongoTemplate.save(new InventoryItem(productId, 5, 4, 1));

        setPhysical(3)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Physical quantity 3 is below the 4 units reserved for orders"));

        assertThat(mongoTemplate.findById(productId, InventoryItem.class))
                .isEqualTo(new InventoryItem(productId, 5, 4, 1));
    }

    @Test
    void setPhysical_whenProductDoesNotExist_thenNotFoundAndNothingIsCreated() throws Exception {
        mockMvc.perform(patch(PATH + "does-not-exist").contentType(APPLICATION_JSON).content("{\"physical\":1}"))
                .andExpect(status().isNotFound());

        assertThat(mongoTemplate.findById("does-not-exist", InventoryItem.class)).isNull();
    }

    @Test
    void findByProductIds_returnsOneEntryPerIdInRequestOrder() throws Exception {
        mongoTemplate.save(new InventoryItem(productId, 5, 2, 3));

        mockMvc.perform(get(PATH.substring(0, PATH.length() - 1)).param("productIds", "never-stocked," + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].productId").value("never-stocked"))
                .andExpect(jsonPath("$[0].available").value(0))
                .andExpect(jsonPath("$[1].productId").value(productId))
                .andExpect(jsonPath("$[1].available").value(3));
    }

    @Test
    void findByProductIds_whenNoIdsOrTooMany_thenBadRequest() throws Exception {
        String root = PATH.substring(0, PATH.length() - 1);
        mockMvc.perform(get(root)).andExpect(status().isBadRequest());
        mockMvc.perform(get(root).param("productIds", "")).andExpect(status().isBadRequest());
        String tooMany = String.join(",", Collections.nCopies(101, "id"));
        mockMvc.perform(get(root).param("productIds", tooMany)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"physical\":null}", "{\"physical\":-1}", "{\"physical\":1000001}"})
    void setPhysical_whenQuantityIsMissingOrOutOfRange_thenBadRequest(String body) throws Exception {
        mockMvc.perform(patch(PATH + productId).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorList[0].field").value("physical"));
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void customer_isForbidden() throws Exception {
        mockMvc.perform(get(PATH + productId)).andExpect(status().isForbidden());
        setPhysical(1).andExpect(status().isForbidden());
    }

    private ResultActions setPhysical(int physical) throws Exception {
        return mockMvc.perform(patch(PATH + productId)
                .contentType(APPLICATION_JSON)
                .content("{\"physical\":%d}".formatted(physical)));
    }
}
