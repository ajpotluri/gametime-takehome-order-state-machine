package com.gametime.checkout.exceptions;

import com.gametime.checkout.domain.OrderState;

/** A caller tried to move an order somewhere the transition table forbids. */
public class InvalidTransitionException extends CheckoutException {
    private final String orderId;
    private final OrderState from;
    private final OrderState to;

    public InvalidTransitionException(String orderId, OrderState from, OrderState to) {
        super("Order " + orderId + " cannot move " + from + " -> " + to
                + "; allowed from " + from + ": " + from.allowedNextStates());
        this.orderId = orderId;
        this.from = from;
        this.to = to;
    }

    public String orderId() {
        return orderId;
    }

    public OrderState from() {
        return from;
    }

    public OrderState to() {
        return to;
    }
}
