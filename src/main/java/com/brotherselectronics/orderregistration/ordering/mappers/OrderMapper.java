package com.brotherselectronics.orderregistration.ordering.mappers;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OrderMapper {
    List<OrderResponseDTO> toDtoResponseList(List<Order> orderList);

    Order toEntity(OrderRequestDTO dto);

    OrderResponseDTO toDtoResponse(Order order);
}