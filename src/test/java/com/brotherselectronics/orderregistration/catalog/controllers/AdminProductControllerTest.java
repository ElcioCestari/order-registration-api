package com.brotherselectronics.orderregistration.catalog.controllers;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Category;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static com.brotherselectronics.orderregistration.testsutils.GenericFactory.buildObjectOfAnyType;
import static com.brotherselectronics.orderregistration.testsutils.JsonUtils.*;
import static java.util.Arrays.stream;
import static java.util.UUID.randomUUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdminProductControllerTest {
    private static final String PATH = "/admin/products";

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;
    private static ProductResponseDTO product;

    /** A product the API accepts: random data would break the limits (name length, two decimal places). */
    private static String validBody() {
        return convertObjectToString(ProductRequestDTO.builder()
                .name("Wireless mouse").description("Two buttons and a scroll wheel")
                .unitPurchasePrice(new BigDecimal("25.00"))
                .unitPurchaseSale(new BigDecimal("49.90"))
                .category(Category.ELETRONIC)
                .build());
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(10)
    void save() throws Exception {
        String reqBody = validBody();
        var response = mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content(reqBody))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        product = convertJsonToObject(response, ProductResponseDTO.class);
        assertThat(product).isNotNull();
        assertThat(product.getId()).isNotNull();
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(11)
    void save_whenSendInvalidBody_thenReturnBadRequest() throws Exception {
        ProductRequestDTO invalidBody = buildObjectOfAnyType(ProductRequestDTO.class);
        invalidBody.setName("");
        mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content(convertObjectToString(invalidBody)))
                .andDo(print())
                .andExpect(status().is4xxClientError());
    }

    /** Stock lives in the inventory module: an old client that still sends it is ignored, not refused. */
    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(12)
    void save_whenAnOldClientSendsStock_thenItIsIgnored() throws Exception {
        String reqBody = """
                {"name":"mouse","unitPurchaseSale":12,"category":"ELETRONIC",
                 "haveInStock":true,"stock":{"quantity":5}}""";
        mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.haveInStock").doesNotExist())
                .andExpect(jsonPath("$.stock").doesNotExist());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(12)
    void save_whenCostAndDescriptionAreOmitted_thenReturnCreated() throws Exception {
        String reqBody = """
                {"name":"cable","unitPurchaseSale":5.90,"category":"ELETRONIC"}""";
        mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unitPurchaseSale").value("5.90"))
                .andExpect(jsonPath("$.unitPurchasePrice").doesNotExist());
    }

    /** The sale price is what a customer pays, so it is required and must be above zero (D3). */
    @ParameterizedTest
    @ValueSource(strings = {"", ",\"unitPurchaseSale\":null", ",\"unitPurchaseSale\":0", ",\"unitPurchaseSale\":-1",
        ",\"unitPurchaseSale\":10000"})
    @WithMockUser(authorities = {"ADMIN"})
    @Order(12)
    void save_whenSalePriceIsMissingOrNotPositive_thenReturnBadRequest(String salePrice) throws Exception {
        String reqBody = """
                {"name":"cable","unitPurchasePrice":3,"category":"ELETRONIC"%s}"""
                .formatted(salePrice);
        mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorList[0].field").value("unitPurchaseSale"));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(13)
    void save_whenBodyIsInvalid_thenErrorReportsStatusName() throws Exception {
        mockMvc.perform(post(PATH)
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value("BAD_REQUEST"));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(20)
    void findById() throws Exception {
        mockMvc.perform(get(PATH + "/" + product.getId()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(30)
    void findAll_dontGivenParamInRequestDontToBeReturnBadRequest() throws Exception {
        String jsonResponse = mockMvc.perform(get("%s/all".formatted(PATH)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var dtos = new ObjectMapper().readValue(jsonResponse, ProductResponseDTO[].class);
        assertThat(stream(dtos).toList()).isNotEmpty();
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(40)
    void update() throws Exception {
        String reqBody = validBody();
        mockMvc.perform(put(PATH + "/" + product.getId()).contentType(APPLICATION_JSON).content(reqBody))
                .andDo(print())
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(41)
    void patchUpdate() throws Exception {
        ProductRequestDTO body = ProductRequestDTO.builder()
                .name(randomUUID().toString())
                .build();

        String response = mockMvc.perform(patch(PATH + "/" + product.getId())
                        .contentType(APPLICATION_JSON)
                        .content(convertObjectToString(body)))
                .andDo(print())
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var productResponseDTO = stringToObject(response, ProductResponseDTO.class);
        assertThat(productResponseDTO).isNotNull();
        assertThat(productResponseDTO.getName()).isEqualTo(body.getName());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(42)
    void patchUpdate_whenSendInvalidBodyThenReturnBadRequest() throws Exception {
        ProductRequestDTO body = ProductRequestDTO.builder()
                .name("")
                .build();

        String response = mockMvc.perform(patch(PATH + "/" + product.getId())
                        .contentType(APPLICATION_JSON)
                        .content(convertObjectToString(body)))
                .andDo(print())
                .andExpect(status().is4xxClientError())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(response).isNotNull();
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    @Order(43)
    void patchUpdate_whenUserIsNotAdmin_thenReturnForbidden() throws Exception {
        mockMvc.perform(patch(PATH + "/" + product.getId())
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\":\"changed by a regular user\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER"})
    @Order(44)
    void writeOperations_whenUserIsNotAdmin_thenReturnForbidden() throws Exception {
        String body = validBody();
        mockMvc.perform(post(PATH).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(PATH + "/" + product.getId()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(PATH + "/" + product.getId() + "/deactivate"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(PATH + "/" + product.getId() + "/activate"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(50)
    void deactivate_isIdempotent() throws Exception {
        for (int call = 0; call < 2; call++) {
            mockMvc.perform(post(PATH + "/" + product.getId() + "/deactivate"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("INACTIVE"));
        }
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(51)
    void findAll_whenFilteredByStatus_thenReturnsOnlyThatStatus() throws Exception {
        mockMvc.perform(get(PATH).param("status", "INACTIVE").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("INACTIVE"))))
                .andExpect(jsonPath("$.content[*].id", hasItem(product.getId())));
        mockMvc.perform(get(PATH + "/all").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status", everyItem(is("ACTIVE"))))
                .andExpect(jsonPath("$[*].id", not(hasItem(product.getId()))));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(51)
    void findAll_whenStatusIsUnknown_thenReturnBadRequest() throws Exception {
        mockMvc.perform(get(PATH).param("status", "DELETED"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(51)
    void update_whenProductIsInactive_thenKeepsItInactive() throws Exception {
        String reqBody = validBody();
        mockMvc.perform(put(PATH + "/" + product.getId()).contentType(APPLICATION_JSON).content(reqBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(52)
    void activate_isIdempotent() throws Exception {
        for (int call = 0; call < 2; call++) {
            mockMvc.perform(post(PATH + "/" + product.getId() + "/activate"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
        }
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(53)
    void activate_whenProductDoesNotExist_thenReturnNotFound() throws Exception {
        mockMvc.perform(post(PATH + "/does-not-exist/activate"))
                .andExpect(status().isNotFound());
    }

    /** One page is at most 100 products: a bigger size is refused instead of becoming a heavy query. */
    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(54)
    void findAll_whenSizeIsAboveTheLimit_thenReturnBadRequest() throws Exception {
        mockMvc.perform(get(PATH).param("size", "100")).andExpect(status().isOk());
        mockMvc.perform(get(PATH).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").exists());
    }

    /** Prices have two decimal places and names a limited length; the API enforces it, not only the form. */
    @ParameterizedTest
    @ValueSource(strings = {",\"unitPurchaseSale\":1.239", ",\"unitPurchasePrice\":2.001,\"unitPurchaseSale\":5",
        ",\"unitPurchaseSale\":5,\"description\":\"%s\""})
    @WithMockUser(authorities = {"ADMIN"})
    @Order(55)
    void save_whenPriceHasTooManyDecimalsOrDescriptionIsTooLong_thenReturnBadRequest(String extra) throws Exception {
        String tooLong = "x".repeat(2001);
        String reqBody = """
                {"name":"cable","category":"ELETRONIC"%s}""".formatted(extra.formatted(tooLong));
        mockMvc.perform(post(PATH).contentType(APPLICATION_JSON).content(reqBody))
                .andExpect(status().isBadRequest());
    }

    /** The field messages reach the screen: they come in Portuguese even if the browser asks for English. */
    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(55)
    void save_whenBodyIsRefused_thenFieldMessagesAreInPortuguese() throws Exception {
        String reqBody = """
                {"name":"cable","unitPurchaseSale":1.239,"category":"ELETRONIC"}""";
        mockMvc.perform(post(PATH).contentType(APPLICATION_JSON).header("Accept-Language", "en-US").content(reqBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorList[0].message")
                        .value(containsString("use até 4 dígitos inteiros e 2 casas decimais")));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(56)
    void save_whenNameIsTooLong_thenReturnBadRequest() throws Exception {
        String reqBody = """
                {"name":"%s","unitPurchaseSale":5,"category":"ELETRONIC"}""".formatted("n".repeat(121));
        mockMvc.perform(post(PATH).contentType(APPLICATION_JSON).content(reqBody))
                .andExpect(status().isBadRequest());
    }

    /** A patch carries only some fields: the missing ones are fine, the present ones follow the same rules. */
    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(57)
    void patchUpdate_validatesOnlyTheFieldsItCarries() throws Exception {
        mockMvc.perform(patch(PATH + "/" + product.getId()).contentType(APPLICATION_JSON)
                        .content("{\"unitPurchaseSale\":7.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPurchaseSale").value("7.50"));
        mockMvc.perform(patch(PATH + "/" + product.getId()).contentType(APPLICATION_JSON)
                        .content("{\"unitPurchaseSale\":7.501}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch(PATH + "/" + product.getId()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"%s\"}".formatted("n".repeat(121))))
                .andExpect(status().isBadRequest());
    }

    /** A product is never removed: the DELETE route is gone. */
    @Test
    @WithMockUser(authorities = {"ADMIN"})
    @Order(60)
    void delete_isNotSupported() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.delete(PATH + "/" + product.getId()))
                .andExpect(status().isMethodNotAllowed());
    }
}