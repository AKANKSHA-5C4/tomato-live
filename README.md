# Tomato Live

Order dispatch and live tracking backend. When an order is READY, the nearest
available rider gets an offer. No order goes to two riders, no rider exceeds
capacity, and customers track the rider live over SSE with an updating ETA.

Live: https://tomato-live-p4ni.onrender.com
Docs: https://tomato-live-p4ni.onrender.com/docs

## Stack
Java 17, Spring Boot 3.2, Spring Security (JWT), JPA + H2, Docker.
One deployable with clear modules: auth, orders, payments, dispatch,
riders/location, tracking (SSE), support.

## Run locally
Set env vars, then run:
- WEBHOOK_SECRET=whsec_aiopen_r2_test
- EVAL_ENABLED=true
- JWT_SECRET=<long random string>

    mvn spring-boot:run

Server: http://localhost:8080

## API contract
- POST /api/auth/register, POST /api/auth/login (JWT; roles customer, restaurant, rider, admin)
- POST /api/orders (Idempotency-Key header; same key returns the same order)
- GET /api/orders/{id} (id, status, total, paymentStatus, riderId)
- POST /api/orders/{id}/status (PLACED -> ACCEPTED -> READY -> PICKED_UP -> DELIVERED, CANCELLED rules; illegal transitions return 409)
- POST /api/riders/{id}/location {lat, lng} (ping every 5s; silent 60s = offline)
- GET /api/riders/{id}/offers -> {offers: [{offer_id, order_id}]}
- POST /api/riders/{id}/offers/{offerId}/accept (30s window, then offer moves to next rider)
- GET /api/orders/{id}/track (SSE: rider location, status, ETA events)
- POST /api/payments/webhook (X-Signature: t=<unix>,v1=<hex HMAC-SHA256(secret, "<t>.<raw body>")>; forged, stale and replayed events rejected; order accepted only after payment succeeds)
- POST /api/support/ask {order_id, question} (grounded answer from real order data via tool call, delay_reason classified for ops; never invents a status)
- POST /api/eval/actors (test hook, enabled with EVAL_ENABLED=true)

Errors use one consistent format: {error, code, message}.

## How double assignment is prevented
Dispatch runs in an async worker driven by a queue, never inside the HTTP
request. Offer creation and accept are guarded by a lock/transaction around
the order and rider capacity check, so parallel dispatch cannot assign two
riders to one order or push a rider over capacity. Accepting after the 30s
timeout returns EXPIRED_OR_INVALID and the offer has already moved to the
next nearest rider.

## Location scaling
Rider pings are small, frequent writes kept in an in-memory geo index keyed
by rider id with last-seen timestamps, so nearest-rider lookup does not hit
the database on every ping. Riders with no ping for 60 seconds are marked
offline and excluded from dispatch. At larger scale this index moves to
Redis GEO / PostGIS behind the same interface.

## Tests
Integration tests cover dispatch races, offer expiry/retry, role
permissions, idempotent order creation and webhook signature/replay checks.
A simulator script creates 200 orders and 100 moving riders.
## Feature status
- Done: JWT auth and roles, idempotent orders, status state machine,
  dispatch with 30s offers and retry, rider location pings, SSE tracking
  with ETA, HMAC payment webhook with replay protection, AI support,
  eval actor test hook, simulator script.
- Not done: real payment provider, persistent Postgres, Redis GEO,
  push notifications.

## Test logins
No seeded accounts. Create users with POST /api/auth/register
(role: customer, restaurant, rider, admin), then POST /api/auth/login
to get a JWT. For evaluation, POST /api/eval/actors creates test
customers, restaurants and riders when EVAL_ENABLED=true.

## AI usage log
AI assistance was used for code scaffolding, debugging deployment and
test issues, and drafting documentation. All endpoints were tested
manually against the live deployment, and design decisions
(dispatch locking, webhook verification, SSE tracking) were reviewed
and verified by me.
