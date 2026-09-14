package com.gametime.checkout.service;

import com.gametime.checkout.controller.dto.NeedsAttentionOrderResponse;
import java.time.LocalDate;

public interface CustomerService {
    NeedsAttentionOrderResponse getNeedsAttentionOrders(LocalDate startDate, LocalDate endDate, String paginationCursor, int limit);
}
