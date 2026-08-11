package com.gametime.checkout.ports;

public record TicketIssuanceRequest(String orderId, String idempotencyKey) {
}
