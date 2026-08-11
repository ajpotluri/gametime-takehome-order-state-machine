package com.gametime.checkout.adapters;

import com.gametime.checkout.domain.Order;
import com.gametime.checkout.ports.OrderRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reference implementation so the service is runnable and the tests exercise a
 * real
 * save/load cycle rather than a mock.
 */
public final class InMemoryOrderRepository implements OrderRepository {

    private final Map<String, Order> store = new ConcurrentHashMap<>();

    @Override
    public void save(Order order) {
        store.put(order.getId(), order);
    }

    @Override
    public Optional<Order> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    public int size() {
        return store.size();
    }
}
