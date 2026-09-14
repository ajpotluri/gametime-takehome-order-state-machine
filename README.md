# Checkout Order State Machine

Built this order state machine service to implement stage-dependent failure recovery and compensating transactions for a ticketing checkout flow.

## API Generating Prompt ( During Interview with Leilani)

> I would Like to implement the API for Customer Service Representatives to retrieve the Needs Attention Orders. Below are the functional Requirements for the API
> 
> 1. Create GET API to retrieve orders with orderState as NEEDS_ATTENTION. 
> 2. Input Parameters would be a Data Range to select the orders in that date range. Date range can be optional and defaulted to last 3 calendar days if not provided. these can be query parameters for the API. 
> 3. I would also add the paginationCursor as a query parameter which would provide the last retrieved orderId.
> 4. Now coming to the response
>     1. Order Id
>     2. Order Status
>     3. Needs Attention Reason
>     4. Days in this state
>     5. Priority
>     6. Notes
>     the above all will be an order object with displaying array of orders.
> At the end we will have last order id which could be used as a page cursor for the next api request
> 
> Non Functional Requirements
> 1. The response must be sorted in the order of priority. priority is calculated by the amount of time the order is in needs attention status.
> 2. should be fault tolerant with respect to db calls. assume db calls for this exercise.
> use spring springboot for this api. it should be structured into controller, service interface and serviceImpl classes with appropriate exception handling and user input validation.

## How to Run

Used Java 17 and Maven for this project. You can run all the tests using:

```bash
mvn clean test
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

## APIs

### Needs Attention Orders API

Retrieves orders that are currently in the `NEEDS_ATTENTION` state, sorted by priority (amount of time in this state, oldest first).

**Endpoint:** `GET /api/v1/customer-service/orders/needs-attention`

#### Request Parameters

| Parameter | Type | Required | Description | Default |
| :--- | :--- | :--- | :--- | :--- |
| `startDate` | string (ISO Date YYYY-MM-DD) | No | The start date to filter orders | Last 3 calendar days |
| `endDate` | string (ISO Date YYYY-MM-DD) | No | The end date to filter orders | Today |
| `paginationCursor` | string | No | The `orderId` of the last retrieved order for cursor-based pagination | `null` |
| `limit` | integer | No | The maximum number of orders to return per page | 50 |

#### Response

```json
{
  "orders": [
    {
      "orderId": "550e8400-e29b-41d4-a716-446655440000",
      "status": "NEEDS_ATTENTION",
      "needsAttentionReason": "Fulfillment failed and void failed",
      "daysInState": 2,
      "priority": 1,
      "notes": "Fulfillment failed and void failed"
    }
  ],
  "nextPaginationCursor": "550e8400-e29b-41d4-a716-446655440000"
}
```

## Tradeoffs I Made

* **In-Memory Repository:** I used an in-memory `ConcurrentHashMap` store for testing so I could keep the prototype lightweight and dependency-free without requiring a database container.
* **Synchronous Execution:** I made the workflows execute synchronously in-process rather than setting up an asynchronous event bus (like Kafka or RabbitMQ).
* **Domain Model Concurrency:** I relied on repository-level locking rather than embedding internal thread locks inside the `Order` entity.

## What I'd Do Differently With More Time

1. **Crash Resilience:** I would persist compensation tasks to a database so void attempts survive process crashes.
2. **Optimistic Locking:** I would add a `@Version` attribute to `Order` for database-level concurrency control.
3. **Client-Provided Idempotency Keys:** I would support client-generated UUID keys so clients can retry requests with updated parameters.
4. **Automated Reconciliation Sweeper:** I would build a background worker to periodically reconcile `NEEDS_ATTENTION` orders against external provider APIs.
