package com.gametime.checkout.exceptions;

/**
 * The provider successfully told us "no". This is a business outcome, not a fault:
 * it is the only payment failure that should reject an order. A gateway timeout is
 * NOT a decline, and conflating the two is how you reject orders the customer could
 * actually pay for.
 */
public class PaymentDeclinedException extends PaymentGatewayException {
    private final String declineCode;

    public PaymentDeclinedException(String declineCode, String message) {
        super(message);
        this.declineCode = declineCode;
    }

    public String declineCode() {
        return declineCode;
    }
}
