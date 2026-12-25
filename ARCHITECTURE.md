# Architecture

## Diagram
Customer/Restaurant/Rider
        |
        v
Spring Boot API (JWT auth, role checks)
        |
        +--> Orders (idempotency, status state machine)
        +--> Payments (HMAC webhook, replay protection)
        +--> Dispatch worker (async queue, nearest rider, 30s offers)
        +--> Riders/Location (in-memory geo index, 60s offline)
        +--> Tracking (SSE: location, status, ETA)
        +--> Support (grounded answers from real order data)
        |
        v
      H2 / JPA

## Data model
- User: id, email, password hash, role (customer/restaurant/rider/admin)
- Order: id, customer, restaurant, status, total, paymentStatus, riderId, idempotencyKey
- Offer: id, orderId, riderId, status, expiresAt
- RiderLocation: riderId, lat, lng, lastSeenAt
- PaymentEvent: eventId, orderId, processedAt (replay protection)

## Key decisions and trade-offs
- Dispatch runs in an async worker, not in the HTTP request, so order
  status updates stay fast and dispatch can retry.
- Offer creation and accept use a lock/transaction around the order and
  rider capacity check. This prevents double assignment and capacity
  overflow, at the cost of some throughput on a single instance.
- Rider locations are kept in an in-memory index because pings are small
  and frequent. This is fast but not shared across instances; at scale
  it moves to Redis GEO / PostGIS behind the same interface.
- SSE is used for tracking instead of WebSockets because updates flow
  one way, server to customer, and SSE is simpler to reconnect.
- H2 keeps deployment to one service. A real deployment would use
  Postgres with migrations.
- Webhooks are verified with HMAC-SHA256 over "<timestamp>.<raw body>",
  stale timestamps and replayed event ids are rejected, and an order is
  accepted only after payment succeeds.
