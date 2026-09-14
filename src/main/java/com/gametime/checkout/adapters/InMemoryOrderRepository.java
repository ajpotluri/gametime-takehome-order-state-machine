package com.gametime.checkout.adapters;

import com.gametime.checkout.domain.Order;
import com.gametime.checkout.ports.OrderRepository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import com.gametime.checkout.domain.OrderState;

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

    @Override
    public List<Order> findNeedsAttentionOrders(Instant from, Instant to) {
        return store.values().stream()
                .filter(order -> order.getState() == OrderState.NEEDS_ATTENTION)
                .filter(order -> {
                    return order.getNeedsAttentionTransition()
                            .map(transition -> {
                                Instant occurredAt = transition.occurredAt();
                                return !occurredAt.isBefore(from) && !occurredAt.isAfter(to);
                            })
                            .orElse(false);
                })
                .collect(Collectors.toList());
    }

    public int size() {
        return store.size();
    }
}
