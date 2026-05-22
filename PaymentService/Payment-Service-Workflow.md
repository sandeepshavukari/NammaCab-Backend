# Payment Service Microservice — Complete Workflow Explanation

---

## 1. High-Level Overview

The **Payment Service** is a Spring Boot 3.5 microservice (Java 21) that handles **online payments for cab rides** using **Stripe Checkout**. It is part of a larger **Cab Booking Management System** with a microservices architecture. It:

- Integrates with **Stripe** (third-party payment gateway) to create checkout sessions and verify payments.
- Communicates with **Auth Service** (user validation) and **Ride Service** (ride details) via **OpenFeign** clients.
- Registers with **Eureka Service Registry** for service discovery.
- Sits behind an **API Gateway** that forwards JWT-authenticated requests with user identity headers.
- Uses **MySQL** as its persistence database.
- Exposes **Swagger/OpenAPI** docs and **Spring Actuator** health endpoints.

---

## 2. Technology Stack

| Component | Technology |
|---|---|
| Framework | Spring Boot 3.5.0, Spring Cloud 2025.0.0 |
| Language | Java 21 |
| Database | MySQL (`payment_service` schema) |
| ORM | Spring Data JPA / Hibernate |
| Payment Gateway | **Stripe** (stripe-java SDK v32.0.0) |
| Inter-service Comms | **Spring Cloud OpenFeign** |
| Service Discovery | **Netflix Eureka Client** |
| Security | **Spring Security** (stateless, header-based auth from API Gateway) |
| Validation | Jakarta Bean Validation + Custom `PaymentValidator` |
| API Docs | **SpringDoc OpenAPI** (Swagger UI) |
| Monitoring | **Spring Actuator** (health, info, metrics, etc.) |
| Config/Secrets | `.env` file loaded via `dotenv-java` + `spring-dotenv` |
| Build | Maven |

---

## 3. Application Startup Flow

### `PaymentServiceApplication.java` (Entry Point)
```
main() → Load .env file (Dotenv) → Set system properties → SpringApplication.run()
```
1. **Loads `.env` file** using `dotenv-java` — this contains sensitive secrets like `STRIPE_SECRET_KEY` and `STRIPE_PUBLISHABLE_KEY`.
2. Sets each env entry as a **Java system property** so Spring can resolve `${STRIPE_SECRET_KEY}` in `application.properties`.
3. **Spring Boot starts** and auto-configures all beans.

### Key Annotations:
- `@SpringBootApplication` — component scanning, auto-config
- `@EnableDiscoveryClient` — registers with Eureka
- `@EnableFeignClients(basePackages = "com.cts.payment.feign")` — enables Feign clients for inter-service calls

### `StripeConfig.java` (Post-Startup)
- Uses `@PostConstruct` to read `stripe.secretKey` from properties and set `Stripe.apiKey` globally.
- This means **every Stripe API call** automatically uses this key.

---

## 4. Security Architecture

### `SecurityConfig.java`
The service does **NOT validate JWTs itself**. Instead, the **API Gateway** validates the JWT and forwards trusted identity headers:

| Header | Purpose |
|---|---|
| `X-User-Id` | Authenticated user's ID |
| `X-User-Role` | User's role (CUSTOMER, DRIVER, ADMIN) |
| `X-User-Email` | User's email |

**Custom `gatewayHeaderFilter`** extracts these headers and creates a `UsernamePasswordAuthenticationToken` in Spring's `SecurityContext`. This allows `@PreAuthorize` annotations to work.

**Publicly accessible endpoints** (no auth needed):
- `/public/**` (success/cancel redirect pages)
- `/v3/api-docs/**`, `/swagger-ui/**` (API docs)
- `/actuator/**` (health checks)

All other endpoints require authentication.

### `FeignClientConfig.java`
When this service calls **other microservices** via Feign, it **forwards the same headers** (`X-User-Id`, `X-User-Role`, `X-User-Email`) from the incoming request so the downstream service can also authenticate the user.

---

## 5. Data Model

### `Payment` Entity (Table: `payments`)

| Column | Type | Description |
|---|---|---|
| `payment_id` | UUID (String) | Auto-generated primary key |
| `user_id` | Long | FK reference to the customer |
| `ride_id` | Long | FK reference to the ride |
| `amount` | Long | Amount in smallest currency unit (e.g., paise for INR) |
| `method` | Enum | CASH, CARD, UPI, WALLET, NET_BANKING |
| `payment_status` | Enum | PENDING, SUCCESS, FAILED, REFUNDED, PAID |
| `timestamp` | LocalDateTime | When the payment record was created |
| `currency` | Enum | INR or USD |
| `stripe_session_id` | String | Stripe Checkout Session ID |

---

## 6. Enums

- **PaymentStatus**: `PENDING` → `PAID` / `FAILED` / `REFUNDED` / `SUCCESS`
- **PaymentMethod**: `CASH`, `CARD`, `UPI`, `WALLET`, `NET_BANKING`
- **Currency**: `INR`, `USD`
- **RideStatus**: `REQUESTED`, `ACCEPTED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`
- **Role**: `CUSTOMER`, `DRIVER`, `ADMIN`

---

## 7. Feign Clients (Inter-Service Communication)

### `AuthServiceClient` → calls **AUTH-SERVICE**
- `GET /api/users/{userId}` — get user by ID
- `GET /api/users/email/{email}` — get user by email (used to resolve `userId` from JWT email)

### `RideBookingServiceClient` → calls **RIDE-SERVICE**
- `GET /api/rides/{rideId}` — get ride details (to verify ride status is COMPLETED before allowing payment)

Both use **Eureka service names** (e.g., `AUTH-SERVICE`, `RIDE-SERVICE`) for load-balanced discovery.

---

## 8. Complete API Endpoints & Workflows

### 8.1 `POST /api/payment/checkout` — **Create Checkout Session**
> **Role**: CUSTOMER only

**This is the MAIN workflow. Here is the step-by-step:**

```
Customer clicks "Pay" → Frontend sends POST /api/payment/checkout
```

**Request Body** (`PaymentRequestDto`):
```json
{
  "rideId": 101,
  "userId": 1,
  "amount": 25000,
  "method": "CARD",
  "currency": "INR"
}
```

**Step-by-step flow:**

1. **Validate request** — `PaymentValidator` checks:
   - Amount is not null, not negative, not > 100,000
   - RideId and UserId are not null
   - (Jakarta validation also checks `@NotNull`, `@Min`)

2. **Fetch user from Auth Service** — calls `AuthServiceClient.getUserByEmail(email, token)`
   - Resolves the authenticated user's `userId` from their email
   - Handles errors: user not found (404), unauthorized (401), service unavailable

3. **Fetch ride from Ride Service** — calls `RideBookingServiceClient.getRideDetailsById(rideId)`
   - **Validates ride status is `COMPLETED`** — payment is ONLY allowed for completed rides
   - If not completed → throws `InvalidPaymentException("Payment can only be initiated for completed rides")`

4. **Idempotency check** — `paymentRepository.existsByRideId(rideId)`
   - If a payment record already exists for this ride → throws `DUPLICATE_PAYMENT` (HTTP 409 Conflict)
   - Prevents double charging

5. **Create Stripe Checkout Session** — builds `SessionCreateParams`:
   - Mode: `PAYMENT` (one-time payment)
   - Line item with product name `RIDE_PAYMENT_{rideId}`, amount, currency
   - Success URL: `http://localhost:8081/public/success/{rideId}`
   - Cancel URL: `http://localhost:8081/public/cancel/{rideId}`
   - Metadata: `rideId`, `userId`
   - Calls `Session.create(params)` → Stripe returns a session with a **checkout URL**

6. **Persist Payment record** — saves to DB with status `PENDING` and the Stripe session ID

7. **Return response** to frontend:
   ```json
   {
     "sessionId": "cs_test_...",
     "checkoutUrl": "https://checkout.stripe.com/pay/cs_test_..."
   }
   ```
   The frontend **redirects the user to `checkoutUrl`** to complete payment on Stripe's hosted page.

---

### 8.2 `POST /api/payment/verify/{rideId}` — **Verify Payment by Polling**
> **Role**: CUSTOMER only

**Called after the user returns from Stripe's checkout page** to check if payment went through.

**Step-by-step flow:**

1. **Fetch user** from Auth Service (same as above)
2. **Find the latest payment record** for this `rideId` + `userId` (ordered by timestamp DESC)
3. **If already `PAID`** → return immediately (skip Stripe call)
4. **Poll Stripe** — `stripeSessionFetcher.fetch(stripeSessionId)` calls `Session.retrieve(sessionId)`
5. **Update status based on Stripe response:**
   - If `session.status == "complete"` AND `session.paymentStatus == "paid"` → mark as **`PAID`**, save to DB
   - If `session.status == "expired"` → mark as **`FAILED`**, save to DB
   - Otherwise → remains **`PENDING`**
6. **Return** `PaymentResponseDto` with current status

---

### 8.3 `GET /api/payment/status/{rideId}` — **Get Payment Status**
> **Role**: CUSTOMER only

1. **First calls `verifyPaymentByPolling()`** to sync with Stripe's latest state
2. Then calls `getPaymentStatus()` which fetches the payment record from DB
3. Returns the current payment status

---

### 8.4 `GET /api/payment/receipt/{rideId}` — **Get Payment Receipt**
> **Role**: CUSTOMER only

1. **First calls `verifyPaymentByPolling()`** to ensure status is up-to-date
2. Fetches the payment record
3. **Only returns receipt if status is `PAID`** — otherwise throws `RECEIPT_NOT_AVAILABLE` (HTTP 422)
4. Returns the full `PaymentResponseDto` as a receipt

---

### 8.5 `POST /api/payment/retry/{rideId}` — **Retry Failed Payment**
> **Role**: CUSTOMER only

**Used when a previous payment failed or the Stripe session expired.**

**Step-by-step flow:**

1. **Fetch user** from Auth Service
2. **Find the latest payment** for this ride+user
3. **Validate retry eligibility:**
   - If `PAID` → reject (`PAYMENT_ALREADY_PAID`, HTTP 409)
   - If `REFUNDED` → reject (`PAYMENT_REFUNDED`, HTTP 422)
   - If `PENDING` → check if Stripe session is still active:
     - If **not expired** → return the **existing session URL** (user can just re-open it)
     - If **expired** → proceed to create a new session
   - If `FAILED` → proceed to create a new session
4. **Create a new Stripe Checkout Session** (same structure as original, product name: `RIDE_PAYMENT_RETRY_{rideId}`)
5. **Persist a new Payment record** (with new UUID, status `PENDING`, new session ID)
6. **Return** the new `sessionId` and `checkoutUrl`

---

### 8.6 `POST /api/payment/{paymentId}/refund` — **Refund Payment** (ADMIN only)
> **Role**: ADMIN only
> **Status**: TODO (not yet implemented, returns null)

---

### 8.7 `GET /public/success/{rideId}` & `GET /public/cancel/{rideId}` — **Post-Payment Redirects**
> **No auth required** (public endpoints)

These are the **Stripe redirect URLs**. After the user completes or cancels payment on Stripe's page:
- **Success** → redirects to `/public/success/{rideId}` → returns "Payment Successful for rideId: X"
- **Cancel** → redirects to `/public/cancel/{rideId}` → returns "Payment Cancelled for rideId: X"

These are simple confirmation pages. The actual status update happens via the **verify/polling** endpoint.

---

## 9. Error Handling

### `InvalidPaymentException` (Custom Runtime Exception)
Carries `HttpStatus` and `errorCode` (e.g., `DUPLICATE_PAYMENT`, `INVALID_RIDE_STATUS`).

### `GlobalExceptionHandler` (`@RestControllerAdvice`)
Catches `InvalidPaymentException` and returns a structured error response:
```json
{
  "timestamp": "2026-04-15T10:30:00",
  "status": 406,
  "error": "Not Acceptable",
  "message": "Payment already initiated for this ride",
  "path": "/api/payment/checkout"
}
```

### Feign Error Handling (in `PaymentServiceImpl`)
Wrapped in try-catch blocks:
- `FeignException.NotFound` → entity not found
- `FeignException.Unauthorized / Forbidden` → auth rejected
- Generic `FeignException` → service unavailable

---

## 10. Validation Layer

### Two levels of validation:

**Level 1 — Jakarta Bean Validation** (on `PaymentRequestDto`):
- `@NotNull` on rideId, userId, amount, method, currency
- `@Min(0)` on amount

**Level 2 — Custom `PaymentValidator`**:
- Amount range: 0 to 100,000
- Null checks on rideId and userId

---

## 11. Complete Request Flow Diagram

```
┌──────────┐     ┌──────────────┐     ┌────────────────┐
│  Client   │────▶│  API Gateway │────▶│ Payment Service│
│ (Frontend)│     │  (JWT Auth)  │     │   (Port 8084)  │
└──────────┘     └──────────────┘     └───────┬────────┘
                                              │
                   ┌──────────────────────────┼──────────────────────┐
                   │                          │                      │
                   ▼                          ▼                      ▼
            ┌─────────────┐          ┌────────────────┐     ┌──────────────┐
            │ Auth Service │          │  Ride Service  │     │    Stripe    │
            │ (Feign Call) │          │  (Feign Call)  │     │   (HTTP API) │
            └─────────────┘          └────────────────┘     └──────────────┘
                                                                    │
                                                                    ▼
                                                           ┌──────────────┐
                                                           │ Stripe Hosted│
                                                           │ Checkout Page│
                                                           └──────────────┘
                                                                    │
                                                                    ▼
                                                           ┌──────────────┐
                                                           │ /public/     │
                                                           │ success or   │
                                                           │ cancel       │
                                                           └──────────────┘
```

---

## 12. End-to-End Happy Path Scenario

1. **Customer completes a ride** (ride status becomes `COMPLETED` in Ride Service)
2. Customer hits **`POST /api/payment/checkout`** with ride details
3. Payment Service validates → calls Auth Service for user → calls Ride Service to verify ride is COMPLETED → checks no duplicate payment exists
4. Creates a **Stripe Checkout Session** → saves Payment record as `PENDING` → returns checkout URL
5. Customer is **redirected to Stripe's hosted payment page** → enters card details → pays
6. Stripe redirects customer to **`/public/success/{rideId}`**
7. Customer (or frontend) hits **`POST /api/payment/verify/{rideId}`**
8. Payment Service polls Stripe → Stripe confirms `status=complete, paymentStatus=paid`
9. Payment record updated to **`PAID`** in MySQL
10. Customer can now call **`GET /api/payment/receipt/{rideId}`** to get the receipt

---

## 13. Key Design Decisions to Highlight

| Decision | Reasoning |
|---|---|
| **Stripe Checkout (hosted page)** | Avoids PCI compliance burden — card data never touches our server |
| **Polling-based verification** | Simple and reliable — no webhook setup needed |
| **Idempotency guard** (`existsByRideId`) | Prevents double-charging for the same ride |
| **Retry mechanism** | Handles expired/failed sessions gracefully by creating new Stripe sessions |
| **Feign + Eureka** | Service-to-service communication with automatic load balancing and discovery |
| **Stateless security** | JWT validated at Gateway; service trusts forwarded headers |
| **Header forwarding** (FeignClientConfig) | Ensures downstream services can also authenticate the user |
| **`.env` for secrets** | Keeps Stripe keys out of source code |
| **Custom validator** | Business rule enforcement beyond basic bean validation |
| **Structured error handling** | Consistent error responses with error codes for frontend consumption |

---

## 14. Project Package Structure Summary

```
com.cts.payment
├── PaymentServiceApplication.java     ← Entry point
├── config/
│   ├── SecurityConfig.java            ← Header-based auth filter
│   ├── StripeConfig.java              ← Stripe API key setup
│   ├── FeignClientConfig.java         ← Header propagation for Feign
│   └── OpenApiConfig.java             ← Swagger/OpenAPI setup
├── controller/
│   ├── PaymentController.java         ← Main REST endpoints (checkout, verify, status, receipt, retry, refund)
│   └── PostPaymentController.java     ← Stripe redirect handlers (success/cancel)
├── service/
│   ├── PaymentService.java            ← Interface
│   └── impl/PaymentServiceImpl.java   ← All business logic
├── model/
│   └── Payment.java                   ← JPA Entity
├── repository/
│   └── PaymentRepository.java         ← Spring Data JPA
├── dto/
│   ├── request/PaymentRequestDto.java ← Checkout request body
│   ├── response/
│   │   ├── PaymentResponseDto.java    ← Standard payment response
│   │   ├── StripeCheckoutResponseDto  ← Session ID + checkout URL
│   │   ├── RideResponseDto.java       ← Ride details from Ride Service
│   │   └── UserResponseDto.java       ← User details from Auth Service
│   └── ErrorResponseDto.java          ← Error response structure
├── feign/
│   ├── AuthServiceClient.java         ← Feign client for Auth Service
│   └── RideBookingServiceClient.java  ← Feign client for Ride Service
├── stripe/
│   ├── StripeSessionFetcher.java      ← Interface (for testability)
│   └── StripeSessionFetcherImpl.java  ← Calls Session.retrieve()
├── enums/                             ← Currency, PaymentMethod, PaymentStatus, RideStatus, Role
├── exception/
│   ├── InvalidPaymentException.java   ← Custom exception with HTTP status + error code
│   └── GlobalExceptionHandler.java    ← @RestControllerAdvice
└── validator/
    └── PaymentValidator.java          ← Business rule validation
```

