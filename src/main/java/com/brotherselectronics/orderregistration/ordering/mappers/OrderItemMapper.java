package com.brotherselectronics.orderregistration.ordering.mappers;

import com.brotherselectronics.orderregistration.domains.mappers.BaseMapper;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemResponseDTO;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface OrderItemMapper extends BaseMapper<OrderItem, OrderItemRequestDTO, OrderItemResponseDTO> {
}