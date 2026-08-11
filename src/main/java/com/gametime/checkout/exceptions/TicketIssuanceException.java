package com.gametime.checkout.exceptions;

/** Fulfilment failed after the payment was authorized. Triggers compensation. */
public class TicketIssuanceException extends CheckoutException {
    public TicketIssuanceException(String message) {
        super(message);
    }

    public TicketIssuanceException(String message, Throwable cause) {
        super(message, cause);
    }
}
