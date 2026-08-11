package com.gametime.checkout.ports;

import com.gametime.checkout.domain.Order;

import java.util.Optional;

public interface OrderRepository {
    void save(Order order);

    Optional<Order> findById(String id);
}
