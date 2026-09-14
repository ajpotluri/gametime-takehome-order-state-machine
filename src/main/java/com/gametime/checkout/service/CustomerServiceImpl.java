package com.gametime.checkout.service;

import com.gametime.checkout.controller.dto.NeedsAttentionOrderDTO;
import com.gametime.checkout.controller.dto.NeedsAttentionOrderResponse;
import com.gametime.checkout.domain.Order;
import com.gametime.checkout.domain.StateTransition;
import com.gametime.checkout.ports.OrderRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class CustomerServiceImpl implements CustomerService {
    
    private final OrderRepository orderRepository;
    private final Clock clock;

    public CustomerServiceImpl(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
        this.clock = Clock.systemUTC();
    }

    public CustomerServiceImpl(OrderRepository orderRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Override
    public NeedsAttentionOrderResponse getNeedsAttentionOrders(LocalDate startDate, LocalDate endDate, String paginationCursor, int limit) {
        if (startDate == null) {
            startDate = LocalDate.now(clock).minusDays(3);
        }
        if (endDate == null) {
            endDate = LocalDate.now(clock);
        }
        
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate cannot be after endDate");
        }

        Instant from = startDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant to = endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusMillis(1);

        List<Order> matchingOrders = orderRepository.findNeedsAttentionOrders(from, to);

        // Sort by priority (time in NEEDS_ATTENTION state) -> oldest first
        matchingOrders.sort(Comparator.comparing(order -> 
                order.getNeedsAttentionTransition().map(StateTransition::occurredAt).orElse(Instant.MAX)));

        int startIndex = 0;
        if (paginationCursor != null && !paginationCursor.isBlank()) {
            for (int i = 0; i < matchingOrders.size(); i++) {
                if (matchingOrders.get(i).getId().equals(paginationCursor)) {
                    startIndex = i + 1;
                    break;
                }
            }
        }

        List<Order> paginatedOrders = matchingOrders.stream()
                .skip(startIndex)
                .limit(limit)
                .collect(Collectors.toList());

        List<NeedsAttentionOrderDTO> dtoList = paginatedOrders.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
                
        for (int i = 0; i < dtoList.size(); i++) {
            dtoList.get(i).setPriority(startIndex + i + 1);
        }

        String nextCursor = null;
        if (!paginatedOrders.isEmpty() && startIndex + limit < matchingOrders.size()) {
            nextCursor = paginatedOrders.get(paginatedOrders.size() - 1).getId();
        }

        NeedsAttentionOrderResponse response = new NeedsAttentionOrderResponse();
        response.setOrders(dtoList);
        response.setNextPaginationCursor(nextCursor);
        return response;
    }

    private NeedsAttentionOrderDTO mapToDTO(Order order) {
        NeedsAttentionOrderDTO dto = new NeedsAttentionOrderDTO();
        dto.setOrderId(order.getId());
        dto.setStatus(order.getState());
        
        StateTransition transition = order.getNeedsAttentionTransition().orElse(null);
        if (transition != null) {
            dto.setNeedsAttentionReason(transition.reason());
            dto.setNotes(transition.reason());
            dto.setDaysInState(ChronoUnit.DAYS.between(transition.occurredAt(), clock.instant()));
        } else {
            dto.setNeedsAttentionReason("Unknown");
            dto.setNotes("Unknown");
            dto.setDaysInState(0);
        }
        
        return dto;
    }
}
