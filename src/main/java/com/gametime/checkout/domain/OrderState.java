package com.gametime.checkout.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The states an order can occupy, plus the transition table defining which
 * moves
 * between them are legal.
 */
public enum OrderState {

    /** Order created. */
    INITIALIZED,

    /** Funds are held at the payment provider. Nothing delivered yet. */
    PAYMENT_AUTHORIZED,

    /** Tickets issued. Terminal. */
    COMPLETED,

    /** Payment declined by the provider. No cleanup was required. Terminal. */
    REJECTED,

    /**
     * Something failed after authorization and the payment was successfully voided.
     * Terminal.
     */
    CANCELLED,

    /**
     * Automated recovery could not reach a clean outcome. Money may be held at the
     * provider with nothing delivered. Requires a human, so it is deliberately NOT
     * terminal: an operator resolves it forward or backward.
     */
    NEEDS_ATTENTION;

    private static final Map<OrderState, Set<OrderState>> ALLOWED_TRANSITIONS;

    static {
        Map<OrderState, Set<OrderState>> table = new EnumMap<>(OrderState.class);
        table.put(INITIALIZED, EnumSet.of(PAYMENT_AUTHORIZED, REJECTED, NEEDS_ATTENTION));
        table.put(PAYMENT_AUTHORIZED, EnumSet.of(COMPLETED, CANCELLED, NEEDS_ATTENTION));
        table.put(NEEDS_ATTENTION, EnumSet.of(COMPLETED, CANCELLED));
        table.put(COMPLETED, EnumSet.noneOf(OrderState.class));
        table.put(REJECTED, EnumSet.noneOf(OrderState.class));
        table.put(CANCELLED, EnumSet.noneOf(OrderState.class));
        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(table);
    }

    public boolean canTransitionTo(OrderState next) {
        return ALLOWED_TRANSITIONS.get(this).contains(next);
    }

    public Set<OrderState> allowedNextStates() {
        return Collections.unmodifiableSet(ALLOWED_TRANSITIONS.get(this));
    }

    public boolean isTerminal() {
        return ALLOWED_TRANSITIONS.get(this).isEmpty();
    }
}
