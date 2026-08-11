package com.gametime.checkout.ports;

/** Stub boundary to the payment provider. */
public interface PaymentGateway {

    /** @return the provider's transaction id. */
    String authorize(AuthorizationRequest request);

    /** Releases a hold. Must be idempotent on {@code idempotencyKey}. */
    void voidPayment(VoidRequest request);
}
