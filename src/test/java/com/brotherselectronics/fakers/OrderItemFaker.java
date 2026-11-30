package com.brotherselectronics.fakers;

import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemResponseDTO;
import com.brotherselectronics.orderregistration.shared.domain.entities.BaseEntityImp;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;

import static java.util.UUID.randomUUID;

public class OrderItemFaker extends BaseEntityImp implements
        EntityFake<OrderItem, OrderItemRequestDTO, OrderItemResponseDTO> {

    public static final int QUANTITY = 10;
    private static final String FAKE_PRODUCT_ID = randomUUID().toString();

    @Override
    public OrderItem getEntity() {
        return OrderItem.builder()
                .quantity(QUANTITY)
                .productId(FAKE_PRODUCT_ID)
                .build();
    }

    @Override
    public OrderItemRequestDTO getRequestDTO() {
        return OrderItemRequestDTO.builder()
                .quantity(QUANTITY)
                .productId(FAKE_PRODUCT_ID)
                .build();
    }

    @Override
    public OrderItemResponseDTO getResponseDTO() {
        return OrderItemResponseDTO.builder()
                .quantity(QUANTITY)
                .productId(FAKE_PRODUCT_ID)
                .build();
    }

}