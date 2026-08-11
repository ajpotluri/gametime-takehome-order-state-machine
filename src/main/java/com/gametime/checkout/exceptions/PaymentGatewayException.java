package com.gametime.checkout.exceptions;

/**
 * The payment provider failed to answer, or answered with an error that is not a
 * decision about the customer's funds. This is an infrastructure problem.
 */
public class PaymentGatewayException extends CheckoutException {
    public PaymentGatewayException(String message) {
        super(message);
    }

    public PaymentGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
