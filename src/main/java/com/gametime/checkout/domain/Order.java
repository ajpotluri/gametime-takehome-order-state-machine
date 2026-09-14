package com.gametime.checkout.domain;

import com.gametime.checkout.exceptions.InvalidTransitionException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

// Pure domain entity representing an Order state machine and its audit log.
public final class Order {

    private final String id;
    private final BigDecimal amount;
    private final Clock clock;
    private final List<StateTransition> history = new ArrayList<>();

    private OrderState state;
    private String paymentTransactionId;

    public static Order create(BigDecimal amount) {
        return new Order(UUID.randomUUID().toString(), amount, Clock.systemUTC());
    }

    public Order(String id, BigDecimal amount, Clock clock) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        this.id = id;
        this.amount = amount;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.state = OrderState.INITIALIZED;
        this.history.add(new StateTransition(null, OrderState.INITIALIZED, clock.instant(), "Order created"));
    }

    // Asserts state without mutating. Used by service to verify preconditions before external side-effects.
    public void assertInState(OrderState expected) {
        if (state != expected) {
            throw new InvalidTransitionException(id, state, expected);
        }
    }

    public void markPaymentAuthorized(String transactionId) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("transactionId must not be blank");
        }
        transitionTo(OrderState.PAYMENT_AUTHORIZED, "Payment authorized (tx=" + transactionId + ")");
        this.paymentTransactionId = transactionId;
    }

    public void reject(String reason) {
        transitionTo(OrderState.REJECTED, "Payment declined: " + defaultReason(reason));
    }

    public void complete() {
        transitionTo(OrderState.COMPLETED, "Tickets issued; order complete");
    }

    public void cancel(String reason) {
        transitionTo(OrderState.CANCELLED, defaultReason(reason));
    }

    public void markNeedsAttention(String reason) {
        transitionTo(OrderState.NEEDS_ATTENTION, defaultReason(reason));
    }

    // Operator entry point for resolving stalled orders
    public void manualResolve(OrderState outcome, String operatorNote) {
        assertInState(OrderState.NEEDS_ATTENTION);
        if (outcome != OrderState.CANCELLED && outcome != OrderState.COMPLETED) {
            throw new IllegalArgumentException("Manual resolution must be CANCELLED or COMPLETED, got " + outcome);
        }
        transitionTo(outcome, "Manually resolved: " + defaultReason(operatorNote));
    }

    private void transitionTo(OrderState next, String reason) {
        if (!state.canTransitionTo(next)) {
            throw new InvalidTransitionException(id, state, next);
        }
        OrderState previous = state;
        state = next;
        history.add(new StateTransition(previous, next, clock.instant(), reason));
    }

    private static String defaultReason(String reason) {
        return (reason == null || reason.isBlank()) ? "No reason provided" : reason;
    }

    public String getId() {
        return id;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public OrderState getState() {
        return state;
    }

    public String getPaymentTransactionId() {
        return paymentTransactionId;
    }

    public List<StateTransition> getHistory() {
        return List.copyOf(history);
    }

    public Optional<StateTransition> getNeedsAttentionTransition() {
        for (int i = history.size() - 1; i >= 0; i--) {
            StateTransition transition = history.get(i);
            if (transition.toState() == OrderState.NEEDS_ATTENTION) {
                return Optional.of(transition);
            }
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "Order[id=" + id + ", state=" + state + ", amount=" + amount + "]";
    }
}
