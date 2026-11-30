package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.shared.repositories.BaseRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends BaseRepository<Order, String> {

    List<Order> findByUserId(String userId);

    @Override
    default Class<Order> getEntityClass() {
        return Order.class;
    }
}