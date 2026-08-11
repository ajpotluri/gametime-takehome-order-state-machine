package com.gametime.checkout.exceptions;

/**
 * The authorize call failed in a way that leaves us unable to say whether funds were
 * held. We cannot reject (the customer may have been charged) and we cannot proceed
 * (we have no transaction id to capture or void against), so the order is parked in
 * NEEDS_ATTENTION and this is thrown so the caller cannot mistake it for success.
 */
public class AuthorizationOutcomeUnknownException extends CheckoutException {
    private final String orderId;
    private final String idempotencyKey;

    public AuthorizationOutcomeUnknownException(String orderId, String idempotencyKey, Throwable cause) {
        super("Authorization outcome unknown for order " + orderId
                + "; reconcile against idempotency key " + idempotencyKey, cause);
        this.orderId = orderId;
        this.idempotencyKey = idempotencyKey;
    }

    public String orderId() {
        return orderId;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }
}
