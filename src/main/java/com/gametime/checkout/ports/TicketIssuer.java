package com.gametime.checkout.ports;

/**
 * Stub boundary to fulfilment. Takes a request rather than an {@code Order} so the
 * aggregate is not handed to third-party code that could mutate it.
 */
public interface TicketIssuer {
    void issueTickets(TicketIssuanceRequest request);
}
