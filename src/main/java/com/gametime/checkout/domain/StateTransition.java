package com.gametime.checkout.domain;

import java.time.Instant;

/** One entry in an order's audit trail. */
public record StateTransition(
                OrderState fromState,
                OrderState toState,
                Instant occurredAt,
                String reason) {
}
