package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderResponseDTO;
import com.brotherselectronics.orderregistration.ordering.mappers.OrderMapper;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderMapper mapper;
    private final OrderRepository orderRepository;

    public List<OrderResponseDTO> findAll() {
        List<Order> orderList = orderRepository.findAll();
        return mapper.toDtoResponseList(orderList);
    }

    public OrderResponseDTO findById(String id) {
        Order order = getOrderFromRepositoryOrThrowNotFoundException(id);
        return mapperToResponseDTO(order);
    }

    public OrderResponseDTO save(OrderRequestDTO dto) {
        Order order = mapperToOrder(dto);
        orderRepository.save(order);
        return mapperToResponseDTO(order);
    }

    public OrderResponseDTO update(OrderRequestDTO dto, String id) {
        Order orderSaved = this.getOrderFromRepositoryOrThrowNotFoundException(id);
        Order orderToSave = mapperToOrder(dto);
        BeanUtils.copyProperties(orderToSave, orderSaved, "id");
        orderRepository.save(orderSaved);
        return mapperToResponseDTO(orderSaved);
    }

    public void delete(String id) {
        this.getOrderFromRepositoryOrThrowNotFoundException(id);
        orderRepository.deleteById(id);
    }

    private Order mapperToOrder(OrderRequestDTO dto) {
        return mapper.toEntity(dto);
    }

    private OrderResponseDTO mapperToResponseDTO(Order order) {
        return mapper.toDtoResponse(order);
    }

    private Order getOrderFromRepositoryOrThrowNotFoundException(String id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Order not found with id: " + id));
    }
}