package com.gametime.checkout.ports;

import java.math.BigDecimal;

/**
 * @param idempotencyKey deterministic for a given order, so a retry after a timeout
 *                       reuses the provider's existing authorization instead of
 *                       creating a second hold on the customer's card.
 */
public record AuthorizationRequest(String orderId, BigDecimal amount, String idempotencyKey) {
}
