package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends MongoRepository<Order, String> {

    List<Order> findByUserId(String userId);

}