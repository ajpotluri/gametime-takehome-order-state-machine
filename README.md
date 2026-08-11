# Checkout Order State Machine

Built this order state machine service to implement stage-dependent failure recovery and compensating transactions for a ticketing checkout flow.

## How to Run

Used Java 17 and Maven for this project. You can run all the tests using:

```bash
mvn clean test
```

## Project Directory Structure

```
.
├── pom.xml                                   # Maven dependencies & build configuration
├── README.md                                 # Project documentation & architectural decisions
└── src/
    ├── main/java/com/gametime/checkout/
    │   ├── domain/                           # Core domain entities, state enums, and transition rules (pure domain logic)
    │   │   ├── Order.java                   # Domain Aggregate managing order lifecycle & transition validation
    │   │   ├── OrderState.java              # Lifecycle states (INITIALIZED, PAYMENT_AUTHORIZED, COMPLETED, etc.)
    │   │   └── StateTransition.java         # Immutable record tracking state history & timestamps
    │   ├── ports/                            # Boundaries/interfaces for external service integrations
    │   │   ├── PaymentGateway.java          # Interface for payment authorization & void operations
    │   │   ├── TicketIssuer.java            # Interface for ticket issuance
    │   │   ├── OrderRepository.java         # Interface for order persistence
    │   │   └── *Request.java                # Value object DTOs passed across port boundaries
    │   ├── service/                          # Application orchestration layer
    │   │   └── CheckoutService.java         # Coordinates domain transitions, side-effects, and failure recovery
    │   ├── adapters/                         # Concrete infrastructure implementations of ports
    │   │   └── InMemoryOrderRepository.java # Thread-safe concurrent map store for testing/prototyping
    │   └── exceptions/                       # Domain and infrastructure exception definitions
    │       ├── CheckoutException.java       # Base exception class
    │       ├── PaymentDeclinedException.java# Direct payment refusal exception
    │       ├── InvalidTransitionException.java # Illegal state machine transition attempt
    │       └── ...                           # Timeout and order lookup exceptions
    └── test/java/com/gametime/checkout/
        ├── domain/                           # Unit tests for domain entity rules and state invariants
        │   └── OrderTest.java
        ├── service/                          # Tests for workflow orchestration, happy path, and failure recovery
        │   └── CheckoutServiceTest.java
        └── support/                          # Test doubles / fakes for external ports
            ├── FakePaymentGateway.java      # Configurable fake for testing payment scenarios (success, decline, timeout)
            └── FakeTicketIssuer.java        # Configurable fake for testing ticket issuance scenarios
```

## What I Built and Why

Separated pure domain transition rules from external side-effects using a clean Architecture/Ports & Adapters (Hexagonal) pattern:

* **`Order` (Domain Aggregate):** Designed this to manage state transitions, enforce validation rules, and maintain an immutable audit log. It has zero dependencies on external frameworks.
* **`CheckoutService` (Orchestrator):** Implemented this service to coordinate external provider calls (`PaymentGateway`, `TicketIssuer`) and handle failure recovery workflows.
* **Ports (`PaymentGateway`, `TicketIssuer`, `OrderRepository`):** Created these interfaces to define explicit boundaries for external integrations and data persistence.

### State Transitions

Modeled the order lifecycle through the following state transitions:

* `INITIALIZED` -> `PAYMENT_AUTHORIZED` -> `COMPLETED` (Happy path)
* `INITIALIZED` -> `REJECTED` (Payment declined)
* `PAYMENT_AUTHORIZED` -> `CANCELLED` (Fulfillment failed, payment successfully voided)
* `PAYMENT_AUTHORIZED` -> `NEEDS_ATTENTION` (Fulfillment failed AND void failed, or ambiguous payment timeout occurred)

### Core Implementation Decisions

1. **Pre-condition validation prior to side-effects:** Added {@code order.assertInState()} checks before invoking external ports to prevent issuing unpaid tickets or placing duplicate payment holds.
2. **Differentiating declines vs timeouts:** Mapped direct payment declines ({@link PaymentDeclinedException}) straight to {@link OrderState#REJECTED}. For ambiguous failures or timeouts, moved orders to {@link OrderState#NEEDS_ATTENTION} with idempotency keys logged so an operator can perform manual reconciliation.
3. **Broad exception handling during compensation:** Caught broad {@code RuntimeException} instances during external calls so that socket timeouts or unhandled client exceptions still trigger compensating void attempts.
4. **Idempotency:** Generated deterministic idempotency keys ({@code orderId:operation}) to safely handle client retries without double-charging or duplicate fulfillment.

## Tradeoffs I Made

* **In-Memory Repository:** I used an in-memory `ConcurrentHashMap` store for testing so I could keep the prototype lightweight and dependency-free without requiring a database container.
* **Synchronous Execution:** I made the workflows execute synchronously in-process rather than setting up an asynchronous event bus (like Kafka or RabbitMQ).
* **Domain Model Concurrency:** I relied on repository-level locking rather than embedding internal thread locks inside the `Order` entity.

## What I'd Do Differently With More Time

1. **Crash Resilience:** I would persist compensation tasks to a database so void attempts survive process crashes.
2. **Optimistic Locking:** I would add a `@Version` attribute to `Order` for database-level concurrency control.
3. **Client-Provided Idempotency Keys:** I would support client-generated UUID keys so clients can retry requests with updated parameters.
4. **Automated Reconciliation Sweeper:** I would build a background worker to periodically reconcile `NEEDS_ATTENTION` orders against external provider APIs.

## How AI Was Leveraged

AI (Antigravity pair-programmer) was used as a force-multiplier throughout this take-home exercise in the following areas:

* **Code Review & Edge-Case Identification:** Leveraged AI to review implementation code to catch subtle edge cases—such as handling ambiguous network timeouts differently than hard payment declines, and ensuring broad exception handling around compensating void transactions.
* **Test Generation & Test Doubles:** Accelerated the creation of comprehensive unit tests and configurable test doubles (`FakePaymentGateway`, `FakeTicketIssuer`), expanding test coverage across edge-case state transition paths.
* **Architecture & Documentation:** Collaborated with AI to refine Hexagonal (Ports & Adapters) package boundaries, structure directory layouts, and document architectural decisions cleanly.
