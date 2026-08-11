package com.gametime.checkout.support;

import com.gametime.checkout.ports.AuthorizationRequest;
import com.gametime.checkout.ports.PaymentGateway;
import com.gametime.checkout.ports.VoidRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Hand-rolled fake rather than a mock: it records every call, which lets tests assert
 * "the card was never charged" — the assertion that actually catches double-charge bugs.
 */
public final class FakePaymentGateway implements PaymentGateway {

    private final List<AuthorizationRequest> authorizations = new ArrayList<>();
    private final List<VoidRequest> voids = new ArrayList<>();

    private String transactionId = "tx_default";
    private Supplier<RuntimeException> authorizeFailure;
    private Supplier<RuntimeException> voidFailure;

    public FakePaymentGateway returningTransactionId(String id) {
        this.transactionId = id;
        return this;
    }

    public FakePaymentGateway failingAuthorizeWith(Supplier<RuntimeException> failure) {
        this.authorizeFailure = failure;
        return this;
    }

    public FakePaymentGateway failingVoidWith(Supplier<RuntimeException> failure) {
        this.voidFailure = failure;
        return this;
    }

    @Override
    public String authorize(AuthorizationRequest request) {
        authorizations.add(request);
        if (authorizeFailure != null) {
            throw authorizeFailure.get();
        }
        return transactionId;
    }

    @Override
    public void voidPayment(VoidRequest request) {
        voids.add(request);
        if (voidFailure != null) {
            throw voidFailure.get();
        }
    }

    public List<AuthorizationRequest> authorizations() {
        return List.copyOf(authorizations);
    }

    public List<VoidRequest> voids() {
        return List.copyOf(voids);
    }

    public int authorizeCallCount() {
        return authorizations.size();
    }

    public int voidCallCount() {
        return voids.size();
    }
}
