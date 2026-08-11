package com.gametime.checkout.exceptions;

/** Distinct from a malformed argument: the id was well-formed, the order isn't there. */
public class OrderNotFoundException extends CheckoutException {
    private final String orderId;

    public OrderNotFoundException(String orderId) {
        super("Order not found: " + orderId);
        this.orderId = orderId;
    }

    public String orderId() {
        return orderId;
    }
}
