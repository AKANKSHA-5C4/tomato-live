# Tamota Live

Food delivery backend: Auth (JWT), Orders (idempotent), Payment webhook (HMAC), Rider dispatch + offers, Live location + SSE tracking, Grounded AI chat.

## Run
```powershell
$env:WEBHOOK_SECRET="whsec_aiopen_r2_test"
mvn spring-boot:run

@'
# Tamota Live

Food delivery backend: Auth (JWT), Orders (idempotent), Payment webhook (HMAC), Rider dispatch + offers, Live location + SSE tracking, Grounded AI chat.

## Run
```powershell
$env:WEBHOOK_SECRET="whsec_aiopen_r2_test"
mvn spring-boot:run
@'
# Tamota Live
Food delivery backend: Auth JWT, Orders idempotent, Payment webhook HMAC, Rider dispatch, Live location, SSE tracking, Grounded AI chat.

## Run
Set env WEBHOOK_SECRET, then: mvn spring-boot:run
Server http://localhost:8080 Docs http://localhost:8080/docs

## Auth
POST /api/auth/login {"userId":"CUST-1","role":"CUSTOMER"}
Header: Authorization Bearer token

## Endpoints
POST /api/orders, GET /api/orders/{id}, POST /api/orders/{id}/status
POST /api/payments/webhook, POST /api/dispatch/{orderId}
POST /api/riders/{id}/location, GET /api/riders/{id}/offers
POST /api/riders/{id}/offers/{offerId}/accept
GET /api/orders/{id}/track SSE
POST /api/ai/chat {"orderId":"id","message":"Where is my order?"}

AI only returns real DB data. No guessed prices or ETAs.
