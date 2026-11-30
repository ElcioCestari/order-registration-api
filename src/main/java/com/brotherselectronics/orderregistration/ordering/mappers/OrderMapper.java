package com.brotherselectronics.orderregistration.ordering.mappers;

import com.brotherselectronics.orderregistration.domains.mappers.BaseMapper;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface OrderMapper extends BaseMapper<Order, OrderRequestDTO, OrderResponseDTO> {
}