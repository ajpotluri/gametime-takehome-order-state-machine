package com.gametime.checkout.controller.dto;

import com.gametime.checkout.domain.OrderState;

public class NeedsAttentionOrderDTO {
    private String orderId;
    private OrderState status;
    private String needsAttentionReason;
    private long daysInState;
    private int priority;
    private String notes;

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public OrderState getStatus() { return status; }
    public void setStatus(OrderState status) { this.status = status; }

    public String getNeedsAttentionReason() { return needsAttentionReason; }
    public void setNeedsAttentionReason(String needsAttentionReason) { this.needsAttentionReason = needsAttentionReason; }

    public long getDaysInState() { return daysInState; }
    public void setDaysInState(long daysInState) { this.daysInState = daysInState; }

    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
