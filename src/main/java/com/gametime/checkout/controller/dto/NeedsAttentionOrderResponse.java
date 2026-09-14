package com.gametime.checkout.controller.dto;

import java.util.List;

public class NeedsAttentionOrderResponse {
    private List<NeedsAttentionOrderDTO> orders;
    private String nextPaginationCursor;

    public List<NeedsAttentionOrderDTO> getOrders() { return orders; }
    public void setOrders(List<NeedsAttentionOrderDTO> orders) { this.orders = orders; }

    public String getNextPaginationCursor() { return nextPaginationCursor; }
    public void setNextPaginationCursor(String nextPaginationCursor) { this.nextPaginationCursor = nextPaginationCursor; }
}
