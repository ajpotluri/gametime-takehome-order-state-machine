package com.gametime.checkout.exceptions;

/** Base type for everything this service throws deliberately. */
public abstract class CheckoutException extends RuntimeException {
    protected CheckoutException(String message) {
        super(message);
    }

    protected CheckoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
