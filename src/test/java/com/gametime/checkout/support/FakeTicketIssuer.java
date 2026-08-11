package com.gametime.checkout.support;

import com.gametime.checkout.ports.TicketIssuanceRequest;
import com.gametime.checkout.ports.TicketIssuer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class FakeTicketIssuer implements TicketIssuer {

    private final List<TicketIssuanceRequest> requests = new ArrayList<>();
    private Supplier<RuntimeException> failure;

    public FakeTicketIssuer failingWith(Supplier<RuntimeException> failure) {
        this.failure = failure;
        return this;
    }

    @Override
    public void issueTickets(TicketIssuanceRequest request) {
        requests.add(request);
        if (failure != null) {
            throw failure.get();
        }
    }

    public List<TicketIssuanceRequest> requests() {
        return List.copyOf(requests);
    }

    public int callCount() {
        return requests.size();
    }
}
