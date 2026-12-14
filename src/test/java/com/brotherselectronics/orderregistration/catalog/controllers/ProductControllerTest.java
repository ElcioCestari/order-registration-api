package com.brotherselectronics.orderregistration.catalog.controllers;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The catalog every profile reads: it shows the sale price and never the cost price (D3), and it accepts no
 * writes, not even from an ADMIN (they go to /admin/products).
 */
@SpringBootTest
class ProductControllerTest {
    private static final String PATH = "/products";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ProductRepository repository;
    private MockMvc mockMvc;
    private Product product;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        product = repository.save(new ProductFaker().getEntity());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findById_showsTheSalePriceButNotTheCost() throws Exception {
        mockMvc.perform(get(PATH + "/" + product.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(product.getId()))
                .andExpect(jsonPath("$.unitPurchaseSale").exists())
                .andExpect(jsonPath("$.unitPurchasePrice").doesNotExist());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findAll_paged_hidesTheCost() throws Exception {
        mockMvc.perform(get(PATH).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].unitPurchaseSale").exists())
                .andExpect(jsonPath("$.content[*].unitPurchasePrice").isEmpty());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findAll_sortsInBothDirections() throws Exception {
        mockMvc.perform(get(PATH).param("sort", "unitPurchaseSale,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].unitPurchaseSale").exists());
    }

    /** The order alone would tell a customer which products cost the store more (D3). */
    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findAll_doesNotSortByTheCost() throws Exception {
        mockMvc.perform(get(PATH).param("sort", "unitPurchasePrice"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findAll_unpaged_hidesTheCost() throws Exception {
        mockMvc.perform(get(PATH + "/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unitPurchaseSale").exists())
                .andExpect(jsonPath("$[*].unitPurchasePrice").isEmpty());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void inactiveProduct_isNotInTheCatalog() throws Exception {
        Product inactive = new ProductFaker().getEntity();
        inactive.deactivate();
        inactive = repository.save(inactive);
        String byId = "$[?(@.id == '%s')]".formatted(inactive.getId());

        mockMvc.perform(get(PATH + "/" + inactive.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PATH).param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content" + byId.substring(1)).isEmpty());
        mockMvc.perform(get(PATH + "/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(byId).isEmpty());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    void findById_hidesTheStatus() throws Exception {
        mockMvc.perform(get(PATH + "/" + product.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    /** The admin and catalog views are cached apart, so a cached admin response never reaches the catalog. */
    @Test
    void findById_afterTheAdminViewWasCached_stillHidesTheCost() throws Exception {
        mockMvc.perform(get("/admin/products/" + product.getId()).with(user("admin").authorities(() -> "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPurchasePrice").exists());

        mockMvc.perform(get(PATH + "/" + product.getId()).with(user("customer").authorities(() -> "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPurchasePrice").doesNotExist());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void writes_areDeniedEvenToAdmin() throws Exception {
        String body = "{\"name\":\"x\",\"unitPurchaseSale\":1,\"category\":\"ELETRONIC\"}";
        mockMvc.perform(post(PATH).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(PATH + "/" + product.getId()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch(PATH + "/" + product.getId()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(PATH + "/" + product.getId()))
                .andExpect(status().isForbidden());
    }
}
