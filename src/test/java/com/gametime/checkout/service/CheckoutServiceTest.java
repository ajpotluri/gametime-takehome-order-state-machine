package com.gametime.checkout.service;

import com.gametime.checkout.adapters.InMemoryOrderRepository;
import com.gametime.checkout.domain.Order;
import com.gametime.checkout.domain.OrderState;
import com.gametime.checkout.exceptions.AuthorizationOutcomeUnknownException;
import com.gametime.checkout.exceptions.InvalidTransitionException;
import com.gametime.checkout.exceptions.OrderNotFoundException;
import com.gametime.checkout.exceptions.PaymentDeclinedException;
import com.gametime.checkout.exceptions.PaymentGatewayException;
import com.gametime.checkout.exceptions.TicketIssuanceException;
import com.gametime.checkout.support.FakePaymentGateway;
import com.gametime.checkout.support.FakeTicketIssuer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckoutServiceTest {

    private static final BigDecimal AMOUNT = new BigDecimal("125.00");

    private InMemoryOrderRepository repository;
    private FakePaymentGateway paymentGateway;
    private FakeTicketIssuer ticketIssuer;
    private CheckoutService checkout;

    @BeforeEach
    void setUp() {
        repository = new InMemoryOrderRepository();
        paymentGateway = new FakePaymentGateway().returningTransactionId("tx_123");
        ticketIssuer = new FakeTicketIssuer();
        checkout = new CheckoutService(repository, paymentGateway, ticketIssuer);
    }

    /** Reads back through the repository so a missing save() would surface. */
    private OrderState persistedStateOf(String orderId) {
        return repository.findById(orderId).orElseThrow().getState();
    }

    private String lastReason(String orderId) {
        Order order = repository.findById(orderId).orElseThrow();
        return order.getHistory().get(order.getHistory().size() - 1).reason();
    }

    @Test
    @DisplayName("happy path: initialized -> payment_authorized -> complete")
    void happyPath() {
        Order order = checkout.createOrder(AMOUNT);

        checkout.authorizePayment(order.getId());
        checkout.completeOrder(order.getId());

        assertEquals(OrderState.COMPLETED, persistedStateOf(order.getId()));
        assertEquals(
                java.util.List.of(OrderState.INITIALIZED, OrderState.PAYMENT_AUTHORIZED, OrderState.COMPLETED),
                order.getHistory().stream().map(h -> h.toState()).toList());
        assertEquals(0, paymentGateway.voidCallCount(), "a successful order must never be voided");
        assertEquals(1, ticketIssuer.callCount());
    }

    @Test
    @DisplayName("payment decline: order is rejected and no cleanup runs")
    void paymentDeclineRejectsWithoutCleanup() {
        paymentGateway.failingAuthorizeWith(
                () -> new PaymentDeclinedException("insufficient_funds", "card has insufficient funds"));
        Order order = checkout.createOrder(AMOUNT);

        checkout.authorizePayment(order.getId());

        assertEquals(OrderState.REJECTED, persistedStateOf(order.getId()));
        assertTrue(lastReason(order.getId()).contains("insufficient_funds"));
        assertEquals(0, paymentGateway.voidCallCount(), "nothing was held, so nothing to void");
        assertEquals(0, ticketIssuer.callCount(), "declined orders must never reach fulfilment");
    }

    @Test
    @DisplayName("completion fails, void succeeds: order is cancelled")
    void completionFailureWithSuccessfulVoidCancels() {
        ticketIssuer.failingWith(() -> new TicketIssuanceException("allocation lost"));
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        Order result = checkout.completeOrder(order.getId());

        assertEquals(OrderState.CANCELLED, result.getState());
        assertEquals(OrderState.CANCELLED, persistedStateOf(order.getId()));
        assertEquals(1, paymentGateway.voidCallCount());
        assertEquals("tx_123", paymentGateway.voids().get(0).transactionId());
        assertTrue(lastReason(order.getId()).contains("allocation lost"));
    }

    @Test
    @DisplayName("completion fails and void fails: NEEDS_ATTENTION, with both causes recorded")
    void completionFailureWithFailedVoidNeedsAttention() {
        ticketIssuer.failingWith(() -> new TicketIssuanceException("allocation lost"));
        paymentGateway.failingVoidWith(() -> new PaymentGatewayException("gateway timeout after 30s"));
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        Order result = checkout.completeOrder(order.getId());

        assertEquals(OrderState.NEEDS_ATTENTION, result.getState());
        assertEquals(OrderState.NEEDS_ATTENTION, persistedStateOf(order.getId()));

        String reason = lastReason(order.getId());
        assertTrue(reason.contains("allocation lost"), "must record what failed to fulfil");
        assertTrue(reason.contains("gateway timeout"), "must record why cleanup failed");
        assertTrue(reason.contains("tx_123"), "must record the transaction a human has to chase");
    }

    @Nested
    @DisplayName("external calls never fire before the precondition is checked")
    class PreconditionsBeforeSideEffects {

        @Test
        @DisplayName("authorizing an already-rejected order does not charge the card again")
        void doesNotReauthorizeARejectedOrder() {
            paymentGateway.failingAuthorizeWith(
                    () -> new PaymentDeclinedException("do_not_honor", "declined"));
            Order order = checkout.createOrder(AMOUNT);
            checkout.authorizePayment(order.getId());
            assertEquals(1, paymentGateway.authorizeCallCount());

            assertThrows(InvalidTransitionException.class, () -> checkout.authorizePayment(order.getId()));

            assertEquals(1, paymentGateway.authorizeCallCount(),
                    "the second attempt must be refused before it reaches the provider");
        }

        @Test
        @DisplayName("authorizing a completed order does not charge the card again")
        void doesNotReauthorizeACompletedOrder() {
            Order order = checkout.createOrder(AMOUNT);
            checkout.authorizePayment(order.getId());
            checkout.completeOrder(order.getId());

            assertThrows(InvalidTransitionException.class, () -> checkout.authorizePayment(order.getId()));

            assertEquals(1, paymentGateway.authorizeCallCount());
            assertEquals(OrderState.COMPLETED, persistedStateOf(order.getId()));
        }

        @Test
        @DisplayName("completing an unauthorized order does not issue tickets")
        void doesNotIssueTicketsForAnUnpaidOrder() {
            Order order = checkout.createOrder(AMOUNT);

            assertThrows(InvalidTransitionException.class, () -> checkout.completeOrder(order.getId()));

            assertEquals(0, ticketIssuer.callCount(),
                    "tickets must never be issued for an order with no authorization");
            assertEquals(OrderState.INITIALIZED, persistedStateOf(order.getId()));
        }
    }

    @Test
    @DisplayName("authorizePayment is idempotent on replay")
    void authorizeIsIdempotent() {
        Order order = checkout.createOrder(AMOUNT);

        checkout.authorizePayment(order.getId());
        checkout.authorizePayment(order.getId());

        assertEquals(1, paymentGateway.authorizeCallCount());
        assertEquals(OrderState.PAYMENT_AUTHORIZED, persistedStateOf(order.getId()));
    }

    @Test
    @DisplayName("completeOrder is idempotent on replay and does not double-issue")
    void completeIsIdempotent() {
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        checkout.completeOrder(order.getId());
        checkout.completeOrder(order.getId());

        assertEquals(1, ticketIssuer.callCount());
        assertEquals(OrderState.COMPLETED, persistedStateOf(order.getId()));
    }

    @Test
    @DisplayName("idempotency keys are deterministic per order and operation")
    void idempotencyKeysAreDeterministic() {
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        assertEquals(order.getId() + ":authorize", paymentGateway.authorizations().get(0).idempotencyKey());
        assertEquals(AMOUNT, paymentGateway.authorizations().get(0).amount());
    }

    @Test
    @DisplayName("an undeclared fulfilment failure still triggers compensation")
    void undeclaredCompletionFailureStillCompensates() {
        // A real ticketing client throws socket timeouts and NPEs, not just the
        // exception the port declares. Narrow catches strand authorized orders.
        ticketIssuer.failingWith(() -> new IllegalStateException("connection pool exhausted"));
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        Order result = checkout.completeOrder(order.getId());

        assertEquals(OrderState.CANCELLED, result.getState());
        assertEquals(1, paymentGateway.voidCallCount(), "the hold must be released regardless of exception type");
    }

    @Test
    @DisplayName("an undeclared void failure still lands in NEEDS_ATTENTION")
    void undeclaredVoidFailureStillNeedsAttention() {
        ticketIssuer.failingWith(() -> new TicketIssuanceException("allocation lost"));
        paymentGateway.failingVoidWith(() -> new RuntimeException("connection reset by peer"));
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());

        Order result = checkout.completeOrder(order.getId());

        assertEquals(OrderState.NEEDS_ATTENTION, result.getState());
        assertTrue(lastReason(order.getId()).contains("connection reset"));
    }

    @Test
    @DisplayName("an ambiguous authorization is parked, persisted, and surfaced to the caller")
    void ambiguousAuthorizationIsNotTreatedAsADecline() {
        // A timeout is not a decline: the provider may have placed the hold. Rejecting
        // here would strand the customer's money with the order looking clean.
        paymentGateway.failingAuthorizeWith(() -> new PaymentGatewayException("read timeout"));
        Order order = checkout.createOrder(AMOUNT);

        AuthorizationOutcomeUnknownException error = assertThrows(
                AuthorizationOutcomeUnknownException.class,
                () -> checkout.authorizePayment(order.getId()));

        assertEquals(OrderState.NEEDS_ATTENTION, persistedStateOf(order.getId()),
                "the ambiguous outcome must be durable, not just thrown");
        assertTrue(lastReason(order.getId()).contains("read timeout"));
        assertTrue(lastReason(order.getId()).contains(order.getId() + ":authorize"),
                "history must carry the key needed to reconcile with the provider");
        assertEquals(order.getId(), error.orderId());
        assertNotNull(error.getCause());
    }

    @Test
    @DisplayName("createOrder persists an initialized order")
    void createOrderPersists() {
        Order order = checkout.createOrder(AMOUNT);

        assertEquals(1, repository.size());
        assertSame(order, checkout.getOrder(order.getId()));
        assertEquals(OrderState.INITIALIZED, order.getState());
    }

    @Test
    @DisplayName("querying an unknown order gives a typed, specific error")
    void unknownOrderThrowsOrderNotFound() {
        OrderNotFoundException error = assertThrows(
                OrderNotFoundException.class, () -> checkout.getOrder("missing"));

        assertEquals("missing", error.orderId());
    }

    @Test
    @DisplayName("an operator can resolve a NEEDS_ATTENTION order")
    void operatorCanResolveNeedsAttention() {
        ticketIssuer.failingWith(() -> new TicketIssuanceException("allocation lost"));
        paymentGateway.failingVoidWith(() -> new PaymentGatewayException("gateway timeout"));
        Order order = checkout.createOrder(AMOUNT);
        checkout.authorizePayment(order.getId());
        checkout.completeOrder(order.getId());

        checkout.resolveManually(order.getId(), OrderState.CANCELLED, "refund confirmed in provider dashboard");

        assertEquals(OrderState.CANCELLED, persistedStateOf(order.getId()));
        assertTrue(lastReason(order.getId()).contains("refund confirmed"));
    }
}
