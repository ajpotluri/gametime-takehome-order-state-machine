package com.gametime.checkout.domain;

import com.gametime.checkout.exceptions.InvalidTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderTest {

    private static final Instant T0 = Instant.parse("2026-08-10T12:00:00Z");
    private static final BigDecimal AMOUNT = new BigDecimal("125.00");

    private Order orderAt(Instant instant) {
        return new Order("order-1", AMOUNT, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("a new order starts INITIALIZED with a creation entry already in history")
    void newOrderIsInitialized() {
        Order order = orderAt(T0);

        assertEquals(OrderState.INITIALIZED, order.getState());
        assertEquals(1, order.getHistory().size());
        assertNull(order.getHistory().get(0).fromState());
        assertEquals(OrderState.INITIALIZED, order.getHistory().get(0).toState());
        assertNull(order.getPaymentTransactionId());
    }

    @Test
    @DisplayName("history records the transition pair and a timestamp from the injected clock")
    void historyRecordsTimestamps() {
        Order order = orderAt(T0);

        order.markPaymentAuthorized("tx_1");

        StateTransition authorized = order.getHistory().get(1);
        assertEquals(OrderState.INITIALIZED, authorized.fromState());
        assertEquals(OrderState.PAYMENT_AUTHORIZED, authorized.toState());
        assertEquals(T0, authorized.occurredAt());
        assertTrue(authorized.reason().contains("tx_1"));
    }

    @Test
    @DisplayName("history is a defensive copy the caller cannot edit")
    void historyIsImmutable() {
        Order order = orderAt(T0);

        assertThrows(UnsupportedOperationException.class, () -> order.getHistory().clear());
        assertEquals(1, order.getHistory().size());
    }

    @Test
    @DisplayName("an illegal transition is refused and leaves state untouched")
    void illegalTransitionIsRefused() {
        Order order = orderAt(T0);

        InvalidTransitionException error = assertThrows(InvalidTransitionException.class, order::complete);

        assertEquals(OrderState.INITIALIZED, error.from());
        assertEquals(OrderState.COMPLETED, error.to());
        assertEquals(OrderState.INITIALIZED, order.getState());
        assertEquals(1, order.getHistory().size(), "a refused transition must not be recorded");
    }

    @ParameterizedTest
    @EnumSource(value = OrderState.class, names = {"COMPLETED", "REJECTED", "CANCELLED"})
    @DisplayName("terminal states allow no further transitions")
    void terminalStatesAreTerminal(OrderState terminal) {
        assertTrue(terminal.isTerminal());
        for (OrderState next : OrderState.values()) {
            assertTrue(!terminal.canTransitionTo(next), terminal + " must not move to " + next);
        }
    }

    @Test
    @DisplayName("NEEDS_ATTENTION is not terminal so an operator can resolve it")
    void needsAttentionIsResolvable() {
        Order order = orderAt(T0);
        order.markPaymentAuthorized("tx_1");
        order.markNeedsAttention("void failed");

        order.manualResolve(OrderState.CANCELLED, "refunded out of band by ops");

        assertEquals(OrderState.CANCELLED, order.getState());
        assertTrue(order.getHistory().get(order.getHistory().size() - 1).reason().contains("out of band"));
    }

    @Test
    @DisplayName("manual resolution rejects nonsense outcomes")
    void manualResolutionValidatesOutcome() {
        Order order = orderAt(T0);
        order.markPaymentAuthorized("tx_1");
        order.markNeedsAttention("void failed");

        assertThrows(IllegalArgumentException.class,
                () -> order.manualResolve(OrderState.INITIALIZED, "nope"));
        assertEquals(OrderState.NEEDS_ATTENTION, order.getState());
    }

    @Test
    @DisplayName("an order cannot be created for a non-positive amount")
    void amountMustBePositive() {
        Clock clock = Clock.fixed(T0, ZoneOffset.UTC);
        assertThrows(IllegalArgumentException.class, () -> new Order("o", BigDecimal.ZERO, clock));
        assertThrows(IllegalArgumentException.class, () -> new Order("o", new BigDecimal("-1"), clock));
    }
}
