package com.gametime.checkout.ports;

public record VoidRequest(String transactionId, String idempotencyKey) {
}
