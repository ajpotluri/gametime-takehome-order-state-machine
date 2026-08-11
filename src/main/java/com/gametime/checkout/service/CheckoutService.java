package com.gametime.checkout.service;

import com.gametime.checkout.domain.Order;
import com.gametime.checkout.domain.OrderState;
import com.gametime.checkout.exceptions.AuthorizationOutcomeUnknownException;
import com.gametime.checkout.exceptions.OrderNotFoundException;
import com.gametime.checkout.exceptions.PaymentDeclinedException;
import com.gametime.checkout.ports.AuthorizationRequest;
import com.gametime.checkout.ports.OrderRepository;
import com.gametime.checkout.ports.PaymentGateway;
import com.gametime.checkout.ports.TicketIssuanceRequest;
import com.gametime.checkout.ports.TicketIssuer;
import com.gametime.checkout.ports.VoidRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Objects;

// Service orchestrating order state transitions and external providers
public final class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final OrderRepository orderRepository;
    private final PaymentGateway paymentGateway;
    private final TicketIssuer ticketIssuer;

    public CheckoutService(OrderRepository orderRepository,
            PaymentGateway paymentGateway,
            TicketIssuer ticketIssuer) {
        this.orderRepository = Objects.requireNonNull(orderRepository, "orderRepository");
        this.paymentGateway = Objects.requireNonNull(paymentGateway, "paymentGateway");
        this.ticketIssuer = Objects.requireNonNull(ticketIssuer, "ticketIssuer");
    }

    public Order createOrder(BigDecimal amount) {
        Order order = Order.create(amount);
        orderRepository.save(order);
        return order;
    }

    public Order authorizePayment(String orderId) {
        Order order = getOrder(orderId);

        // Idempotent short-circuit on retries
        if (order.getState() == OrderState.PAYMENT_AUTHORIZED) {
            return order;
        }

        // Verify state precondition before making external payment call
        order.assertInState(OrderState.INITIALIZED);

        String idempotencyKey = idempotencyKey(order, "authorize");
        try {
            String transactionId = paymentGateway.authorize(
                    new AuthorizationRequest(order.getId(), order.getAmount(), idempotencyKey));
            order.markPaymentAuthorized(transactionId);

        } catch (PaymentDeclinedException declined) {
            // Direct decline from provider -> Clean REJECTED state, no void needed
            order.reject(declined.declineCode() + " " + declined.getMessage());
            log.info("Order {} payment declined: {}", order.getId(), declined.declineCode());

        } catch (RuntimeException ambiguous) {
            // Ambiguous failure (e.g. timeout) -> Flag NEEDS_ATTENTION to avoid stranding
            // funds
            order.markNeedsAttention("Authorization outcome unknown: " + ambiguous.getMessage()
                    + "; reconcile against idempotencyKey=" + idempotencyKey);
            orderRepository.save(order);
            log.error("Order {} authorization outcome unknown; manual reconciliation required", order.getId(),
                    ambiguous);
            throw new AuthorizationOutcomeUnknownException(order.getId(), idempotencyKey, ambiguous);
        }

        orderRepository.save(order);
        return order;
    }

    public Order completeOrder(String orderId) {
        Order order = getOrder(orderId);

        if (order.getState() == OrderState.COMPLETED) {
            return order;
        }

        // Verify precondition before calling ticketing provider
        order.assertInState(OrderState.PAYMENT_AUTHORIZED);

        try {
            ticketIssuer.issueTickets(
                    new TicketIssuanceRequest(order.getId(), idempotencyKey(order, "issue")));
        } catch (RuntimeException completionFailure) {
            compensate(order, completionFailure);
            orderRepository.save(order);
            return order;
        }

        // order.complete() is outside try block so internal DB bugs don't void valid
        // tickets
        order.complete();
        orderRepository.save(order);
        return order;
    }

    public Order resolveManually(String orderId, OrderState outcome, String operatorNote) {
        Order order = getOrder(orderId);
        order.manualResolve(outcome, operatorNote);
        orderRepository.save(order);
        log.info("Order {} manually resolved to {}", order.getId(), outcome);
        return order;
    }

    public Order getOrder(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private void compensate(Order order, RuntimeException completionFailure) {
        String idempotencyKey = idempotencyKey(order, "void");
        try {
            paymentGateway.voidPayment(
                    new VoidRequest(order.getPaymentTransactionId(), idempotencyKey));
            order.cancel("Completion failed (" + completionFailure.getMessage() + "); payment voided cleanly");
            log.warn("Order {} cancelled after fulfillment failure; payment voided", order.getId(), completionFailure);

        } catch (RuntimeException voidFailure) {
            order.markNeedsAttention(
                    "Completion failed (" + completionFailure.getMessage() + ") AND void failed ("
                            + voidFailure.getMessage() + "); transactionId="
                            + order.getPaymentTransactionId()
                            + ", idempotencyKey=" + idempotencyKey);
            voidFailure.addSuppressed(completionFailure);
            log.error("Order {} NEEDS_ATTENTION: payment held but fulfillment failed", order.getId(), voidFailure);
        }
    }

    private static String idempotencyKey(Order order, String operation) {
        return order.getId() + ":" + operation;
    }
}
