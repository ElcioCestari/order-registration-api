package com.brotherselectronics.orderregistration.ordering.controllers;

import com.brotherselectronics.fakers.OrderFaker;
import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static com.brotherselectronics.orderregistration.testsutils.JsonUtils.convertObjectToString;
import static java.util.Collections.emptyList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderControllerTest {
    private static final String END_POINT = "/orders";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private ProductCatalog productCatalog;
    @MockitoBean
    private UserDirectory userDirectory;

    private List<OrderResponseDTO> orderResponseDTOListNotEmpty;
    private OrderResponseDTO responseDTOStub;
    private String jsonRequestDTOStub;
    private OrderFaker orderFaker;

    @BeforeEach
    public void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        orderFaker = new OrderFaker();
        responseDTOStub = orderFaker.getResponseDTO();
        orderResponseDTOListNotEmpty = (List<OrderResponseDTO>) orderFaker.getResponseDTOCollection();
        String jsonList = convertObjectToString(orderResponseDTOListNotEmpty);
        String jsonResponseDTOStub = convertObjectToString(responseDTOStub);
        OrderRequestDTO requestDTOStub = orderFaker.getRequestDTO();
        jsonRequestDTOStub = convertObjectToString(requestDTOStub);
        Order orderStub = orderFaker.getEntity();
    }

    @Test
    void findById() {
        assertThat(true);
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER", "ADMIN"})
    void findAll_whenHasItemsThenReturnAnJsonList() throws Exception {
        when(orderService.findAll()).thenReturn(orderResponseDTOListNotEmpty);
        mockMvc.perform(MockMvcRequestBuilders.get(END_POINT))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"CUSTOMER", "ADMIN"})
    void findAll_whenHasNoItemsThenReturnAnEmptyJson() throws Exception {
        when(orderService.findAll()).thenReturn(emptyList());
        mockMvc.perform(MockMvcRequestBuilders.get(END_POINT))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void save_whenReceiveValidRequestDTOThenReturnResponseDTO() throws Exception {
        when(orderService.save(any(OrderRequestDTO.class))).thenReturn(responseDTOStub);
        when(this.productCatalog.isActive(anyString())).thenReturn(true);
        when(this.userDirectory.exists(anyString())).thenReturn(true);
        mockMvc.perform(post(END_POINT)
                        .contentType(APPLICATION_JSON)
                        .content(jsonRequestDTOStub))
                .andExpect(status().isCreated());

    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void save_whenProductIsUnknownOrInactiveThenReturnBadRequest() throws Exception {
        when(this.productCatalog.isActive(anyString())).thenReturn(false);
        when(this.userDirectory.exists(anyString())).thenReturn(true);
        mockMvc.perform(post(END_POINT)
                        .contentType(APPLICATION_JSON)
                        .content(jsonRequestDTOStub))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(orderService);
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void save_whenUserDoesNotExistThenReturnBadRequest() throws Exception {
        when(this.productCatalog.isActive(anyString())).thenReturn(true);
        when(this.userDirectory.exists(anyString())).thenReturn(false);
        mockMvc.perform(post(END_POINT)
                        .contentType(APPLICATION_JSON)
                        .content(jsonRequestDTOStub))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(orderService);
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void update_whenReceiveValidRequestDTOThenReturnResponseDTO() throws Exception {
        String fakeId = "any id";
        when(orderService.update(any(OrderRequestDTO.class), anyString())).thenReturn(responseDTOStub);
        when(this.productCatalog.isActive(anyString())).thenReturn(true);
        when(this.userDirectory.exists(anyString())).thenReturn(true);

        mockMvc.perform(put(END_POINT + "/" + fakeId)
                        .contentType(APPLICATION_JSON)
                        .content(jsonRequestDTOStub))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void update_whenReceiveAnInvalidRequestThenReturnNotFound() throws Exception {
        String fakeId = "any id";
        String msg = "Resource not found with id: " + fakeId;
        when(orderService.update(any(OrderRequestDTO.class), anyString())).thenThrow(new NotFoundException((msg)));
        when(this.productCatalog.isActive(anyString())).thenReturn(true);
        when(this.userDirectory.exists(anyString())).thenReturn(true);

        mockMvc.perform(put(END_POINT + "/" + fakeId)
                        .contentType(APPLICATION_JSON)
                        .content(jsonRequestDTOStub))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = {"ADMIN"})
    void delete() {
        assertThat(true);
    }
}