# Cab Booking Management System — Complete Project Workflow

---

## 1. Project Overview

The **Cab Booking Management System** is a full-fledged **microservices-based** application built using **Spring Boot** and **Spring Cloud**. It simulates a real-world ride-hailing platform (like Uber/Ola) where customers can book rides, drivers can accept and complete rides, payments are processed via **Stripe**, and customers can rate drivers.

The system is composed of **7 independently deployable services**, each with its own database, communicating via **REST APIs** and **OpenFeign** clients, registered with a central **Eureka Service Registry**, and accessed through a single **API Gateway**.

---

## 2. Architecture Overview

```
                              ┌─────────────────────────────┐
                              │       SERVICE REGISTRY       │
                              │     (Eureka Server:8761)     │
                              └──────────┬──────────────────┘
                                         │ All services register here
                                         │
┌──────────┐    HTTP     ┌───────────────┴────────────────┐
│           │───────────▶│         API GATEWAY             │
│  Client   │            │    (Spring Cloud Gateway:9090)  │
│ (Browser/ │◀───────────│    JWT Validation + Routing     │
│ Postman)  │            └───┬─────┬──────┬─────┬─────┬───┘
└──────────┘                 │     │      │     │     │
          ┌──────────────────┘     │      │     │     └──────────────────┐
          ▼                        ▼      │     ▼                        ▼
┌─────────────────┐  ┌──────────────┐ │ ┌───────────────┐  ┌────────────────┐
│  AUTH SERVICE    │  │ RIDE SERVICE │ │ │DRIVER SERVICE │  │ RATING SERVICE │
│  (UserMgmt)     │  │ (RideBooking)│ │ │(DriverMgmt)   │  │ (RatingFdback) │
│  Port: 8081     │  │ Port: 8083   │ │ │ Port: 8082    │  │ Port: 8085     │
│  DB: user_mgmt  │  │ DB: ride_svc │ │ │ DB: driver_svc│  │ DB: rating_svc │
└────────┬────────┘  └──────┬───────┘ │ └───────┬───────┘  └────────┬───────┘
         │                  │         │         │                    │
         │    Feign calls   │         │         │   Feign calls      │
         ◀──────────────────┘         │         └───────────▶────────┘
         ◀────────────────────────────┼─────────────────────┘
                                      │
                                      ▼
                           ┌─────────────────────┐
                           │   PAYMENT SERVICE    │
                           │    Port: 8084        │
                           │  DB: payment_service │
                           │  Integrates: Stripe  │
                           └─────────────────────┘
```

---

## 3. All Services at a Glance

| # | Service | Eureka Name | Port | Database | Key Role |
|---|---------|-------------|------|----------|----------|
| 1 | **Service Registry** | — (server itself) | 8761 | None | Eureka Server — central service discovery |
| 2 | **API Gateway** | ApiGateway | 9090 | None | Single entry point, JWT validation, request routing |
| 3 | **User Management** | AUTH-SERVICE | 8081 | `user_mgmt` (MySQL) | Registration, login, JWT issuance, password reset, email |
| 4 | **Driver Management** | DRIVER-SERVICE | 8082 | `driver_service` (MySQL) | Driver profiles, vehicle details, availability status |
| 5 | **Ride Booking** | RIDE-SERVICE | 8083 | `ride_service` (MySQL) | Ride lifecycle: book → accept → in-progress → complete/cancel |
| 6 | **Payment Service** | PAYMENT-SERVICE | 8084 | `payment_service` (MySQL) | Stripe checkout, payment verification, receipts, retry |
| 7 | **Rating & Feedback** | RATING-SERVICE | 8085 | `rating_service` (MySQL) | Post-ride driver ratings and feedback |

---

## 4. Technology Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.2.5 / 3.5.0 |
| Cloud | Spring Cloud 2023.0.1 / 2025.0.0 |
| Service Discovery | Netflix Eureka (Server + Client) |
| API Gateway | Spring Cloud Gateway (Reactive) |
| Security | Spring Security + JWT (JJWT library) |
| Inter-service Comms | Spring Cloud OpenFeign |
| ORM | Spring Data JPA / Hibernate |
| Database | MySQL (separate DB per service) |
| Payment | Stripe Checkout (stripe-java SDK v32) |
| Email | Spring Mail (SMTP) |
| API Docs | SpringDoc OpenAPI / Swagger UI |
| Monitoring | Spring Boot Actuator |
| Build | Maven (multi-module parent POM) |
| Utilities | Lombok, dotenv-java |

---

## 5. Service-by-Service Deep Dive

---

### 5.1 SERVICE REGISTRY (Eureka Server) — Port 8761

**Purpose**: Central service registry where all microservices register themselves. Enables services to discover and communicate with each other by **logical name** instead of hardcoded URLs.

**How it works**:
- Annotated with `@EnableEurekaServer`
- Runs on port `8761`
- `register-with-eureka=false` and `fetch-registry=false` — it doesn't register with itself
- All other services set `eureka.client.service-url.defaultZone=http://localhost:8761/eureka/`
- Eureka Dashboard: `http://localhost:8761` — shows all registered services

**Why it matters**: Without Eureka, every service would need hardcoded IPs/ports for other services. With Eureka, a Feign client just says `@FeignClient(name = "AUTH-SERVICE")` and Eureka resolves it to `http://localhost:8081` automatically, with load balancing support.

---

### 5.2 API GATEWAY (Spring Cloud Gateway) — Port 9090

**Purpose**: Single entry point for ALL client requests. Handles **JWT authentication** and **request routing** to downstream services.

**Key Components**:

#### `JwtAuthFilter.java` (Global Filter)
This is the **security heart** of the entire system:

1. Every request hits the gateway first
2. **Public URLs** are skipped (no auth needed):
   - `/api/users/register`, `/api/users/login`, `/api/users/forgot-password`, `/api/users/reset-password`, `/api/users/refresh`
3. For all other requests:
   - Extracts `Authorization: Bearer <token>` header
   - **Parses and validates the JWT** using the shared secret key
   - Extracts claims: `userId`, `role`, `email` (subject)
   - **Injects identity headers** into the request before forwarding:
     - `X-User-Id` → user's ID
     - `X-User-Role` → user's role (CUSTOMER/DRIVER/ADMIN)
     - `X-User-Email` → user's email
   - If token is missing/invalid → returns **401 Unauthorized**

#### Route Configuration
The gateway routes requests based on URL path patterns:

| Path Pattern | Routed To | Eureka Name |
|---|---|---|
| `/api/users/**` | User Management | AUTH-SERVICE |
| `/api/rides/**` | Ride Booking | RIDE-SERVICE |
| `/api/drivers/**` | Driver Management | DRIVER-SERVICE |
| `/api/ratings/**` | Rating & Feedback | RATING-SERVICE |
| `/api/payment/**` | Payment Service | PAYMENT-SERVICE |
| `/public/**` | Payment Service | PAYMENT-SERVICE |

All routes use `lb://` prefix (load-balanced via Eureka).

---

### 5.3 USER MANAGEMENT (AUTH-SERVICE) — Port 8081

**Purpose**: Handles all **user authentication and authorization** — registration, login, JWT generation, password reset, token refresh, and user lookup (used by other services).

#### Database: `users` table

| Column | Type | Description |
|---|---|---|
| userId | Long (PK, auto) | Primary key |
| name | String | User's full name |
| email | String (unique) | Login identifier |
| password | String | BCrypt-hashed password |
| phone | String | Phone number |
| role | Enum | CUSTOMER, DRIVER, or ADMIN |
| createdAt | LocalDateTime | Registration timestamp |

Also has tables for: `refresh_tokens`, `password_reset_tokens`

#### Data Seeder
On startup, a `DataSeeder` (CommandLineRunner) auto-creates a default **ADMIN** account:
- Email: `admin@carbooking.com`
- Password: `Admin@123`
- Role: `ADMIN`

#### API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| POST | `/api/users/register` | Public | Register new user (CUSTOMER/DRIVER/ADMIN) |
| POST | `/api/users/login` | Public | Login → returns JWT access token + refresh token |
| POST | `/api/users/forgot-password` | Public | Sends password reset email with token link |
| POST | `/api/users/reset-password` | Public | Reset password using email token |
| POST | `/api/users/refresh` | Public | Get new access token using refresh token |
| POST | `/api/users/logout` | Auth | Revoke refresh token (single device) |
| POST | `/api/users/logout-all` | Auth | Revoke all refresh tokens (all devices) |
| GET | `/api/users/{userId}` | Auth | Get user by ID (Feign endpoint for other services) |
| GET | `/api/users/email/{email}` | Auth | Get user by email (Feign endpoint for other services) |

#### JWT Token Structure
Generated by `JwtUtils.java`:
```json
{
  "sub": "customer@example.com",    // email
  "role": "CUSTOMER",
  "type": "ACCESS",
  "userId": 1,
  "iat": 1713168000,
  "exp": 1713254400
}
```
Signed with HMAC-SHA key (shared between Auth Service and API Gateway).

#### Login Flow
1. User sends `POST /api/users/login` with `{email, password}`
2. AuthService finds user by email → verifies BCrypt password
3. Generates JWT access token (contains email, role, userId)
4. Generates UUID-based refresh token → saved to DB (expires in 7 days)
5. Returns `{accessToken, refreshToken, role, message}`

#### Password Reset Flow
1. `POST /forgot-password` → generates UUID token → saves to DB (15min expiry) → sends HTML email via SMTP
2. User clicks email link → `POST /reset-password` with `{token, newPassword}` → validates token → updates password

---

### 5.4 DRIVER MANAGEMENT (DRIVER-SERVICE) — Port 8082

**Purpose**: Manages **driver profiles**, vehicle details, and driver **availability status**.

#### Database: `drivers` table

| Column | Type | Description |
|---|---|---|
| driverId | Long (PK, auto) | Primary key |
| authUserId | Long (unique) | References userId in AUTH-SERVICE |
| licenseNumber | String | Driving license number |
| vehicleNumber | String | Validated format: e.g., `TN01AB1234` |
| model | String | Vehicle model name |
| type | String | Vehicle type (Sedan, SUV, etc.) |
| status | Enum | AVAILABLE, BUSY, OFFLINE |

**Vehicle** is an `@Embeddable` with regex validation on vehicle number format.

#### Feign Dependency
- Calls `AUTH-SERVICE` via `UserClient` → `GET /api/users/{userId}` to fetch user details (name, email, phone) for responses.

#### API Endpoints

| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/api/drivers/profile` | DRIVER | Create driver profile (license + vehicle) |
| GET | `/api/drivers/profile` | DRIVER | Get my own profile |
| GET | `/api/drivers/{driverId}` | Any | Get driver by ID (used by other services) |
| GET | `/api/drivers/available` | Any | Get all drivers with status AVAILABLE |
| GET | `/api/drivers` | ADMIN | Get all drivers |
| PUT | `/api/drivers/status` | DRIVER | Update status (AVAILABLE / BUSY / OFFLINE) |

#### Driver Onboarding Flow
1. User registers with role `DRIVER` in Auth Service
2. Driver calls `POST /api/drivers/profile` with license and vehicle details
3. Service verifies user role is DRIVER via Feign → Auth Service
4. Creates profile with status `OFFLINE`
5. Driver sets status to `AVAILABLE` when ready to accept rides

---

### 5.5 RIDE BOOKING (RIDE-SERVICE) — Port 8083

**Purpose**: Manages the **entire ride lifecycle** — from booking to completion/cancellation, including fare calculation.

#### Database: `rides` table

| Column | Type | Description |
|---|---|---|
| rideId | Long (PK, auto) | Primary key |
| userId | Long | Customer's userId (from Auth Service) |
| driverId | Long (nullable) | Assigned driver's userId |
| pickupLocation | String | Pickup address |
| dropoffLocation | String | Dropoff address |
| fare | BigDecimal | Calculated fare |
| status | Enum | REQUESTED, ACCEPTED, IN_PROGRESS, COMPLETED, CANCELLED |
| createdAt | LocalDateTime | Ride creation time |
| updatedAt | LocalDateTime | Last status update time |

Has DB indexes on `userId`, `driverId`, `status` for query performance.

#### Fare Calculation Service
Simulated fare formula:
```
fare = BASE_FARE (₹50) + PER_KM_RATE (₹12) × simulated_distance
```
Distance is simulated using hash of pickup/dropoff strings (3–32 km range). In production, this would integrate with a Maps API.

#### Ride Status State Machine
```
REQUESTED → ACCEPTED → IN_PROGRESS → COMPLETED
    │           │
    └→ CANCELLED └→ CANCELLED
```
- `REQUESTED`: Customer books ride, waiting for driver
- `ACCEPTED`: Driver accepts or admin assigns driver
- `IN_PROGRESS`: Driver starts the trip
- `COMPLETED`: Driver ends the trip (triggers payment eligibility)
- `CANCELLED`: Customer cancels (only before COMPLETED)

Invalid transitions are rejected (e.g., COMPLETED → CANCELLED).

#### Feign Dependency
- Calls `AUTH-SERVICE` via `AuthServiceClient` → to resolve `userId` from email and validate user/driver roles.

#### API Endpoints

| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/api/rides/book` | CUSTOMER | Book a new ride |
| PUT | `/api/rides/accept/{rideId}` | DRIVER | Driver accepts a ride |
| PUT | `/api/rides/assign/{rideId}` | ADMIN | Admin assigns driver to ride |
| PUT | `/api/rides/status/{rideId}` | DRIVER | Update ride to IN_PROGRESS or COMPLETED |
| PUT | `/api/rides/cancel/{rideId}` | CUSTOMER | Cancel own ride |
| GET | `/api/rides/my-rides` | CUSTOMER | Get all my rides (customer) |
| GET | `/api/rides/my-rides/driver` | DRIVER | Get all my rides (driver) |
| GET | `/api/rides/{rideId}` | Any auth | Get ride by ID |
| GET | `/api/rides/user/{userId}` | CUSTOMER/ADMIN | Get rides by customer |
| GET | `/api/rides/driver/{driverId}` | DRIVER/ADMIN | Get rides by driver |
| GET | `/api/rides/available` | DRIVER | Get all REQUESTED rides (available to accept) |

#### Ride Booking Flow
1. Customer sends `POST /api/rides/book` with `{pickupLocation, dropoffLocation}`
2. Service calls Auth Service (Feign) to get userId from email
3. FareCalculationService calculates the fare
4. Creates Ride entity with status `REQUESTED`
5. Returns ride details with fare to customer

---

### 5.6 PAYMENT SERVICE — Port 8084

**Purpose**: Handles **payment processing** via **Stripe Checkout** — creates payment sessions, verifies payments, provides receipts, and supports retry for failed payments.

#### Database: `payments` table

| Column | Type | Description |
|---|---|---|
| payment_id | UUID (String) | Primary key |
| user_id | Long | Customer's userId |
| ride_id | Long | Associated rideId |
| amount | Long | Amount in smallest currency unit (paise) |
| method | Enum | CASH, CARD, UPI, WALLET, NET_BANKING |
| payment_status | Enum | PENDING, PAID, FAILED, REFUNDED |
| currency | Enum | INR, USD |
| stripe_session_id | String | Stripe Checkout Session ID |
| timestamp | LocalDateTime | Payment creation time |

#### Feign Dependencies
- Calls `AUTH-SERVICE` → resolve userId from email
- Calls `RIDE-SERVICE` → verify ride status is COMPLETED before allowing payment

#### Stripe Integration
- Uses **Stripe Checkout** (hosted payment page) — avoids PCI compliance burden
- `StripeConfig` sets the API key at startup via `@PostConstruct`
- `StripeSessionFetcher` interface wraps `Session.retrieve()` for testability

#### API Endpoints

| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/api/payment/checkout` | CUSTOMER | Create Stripe checkout session |
| POST | `/api/payment/verify/{rideId}` | CUSTOMER | Poll Stripe to verify payment status |
| GET | `/api/payment/status/{rideId}` | CUSTOMER | Get current payment status |
| GET | `/api/payment/receipt/{rideId}` | CUSTOMER | Get payment receipt (only if PAID) |
| POST | `/api/payment/retry/{rideId}` | CUSTOMER | Retry failed/expired payment |
| POST | `/api/payment/{paymentId}/refund` | ADMIN | Refund payment (TODO) |
| GET | `/public/success/{rideId}` | Public | Stripe redirect — payment success |
| GET | `/public/cancel/{rideId}` | Public | Stripe redirect — payment cancelled |

#### Payment Checkout Flow
1. Customer calls `POST /api/payment/checkout` with `{rideId, amount, method, currency}`
2. Validates request → fetches user (Feign→Auth) → fetches ride (Feign→Ride)
3. **Validates ride status is COMPLETED** — only completed rides can be paid for
4. **Idempotency check** — prevents duplicate payments for the same ride
5. Creates **Stripe Checkout Session** with line item details
6. Saves payment record with status `PENDING` and stripe session ID
7. Returns `{sessionId, checkoutUrl}` — frontend redirects user to Stripe

#### Payment Verification Flow (Polling)
1. After Stripe payment, customer calls `POST /api/payment/verify/{rideId}`
2. Fetches latest payment record from DB
3. If already PAID → returns immediately
4. Polls Stripe API → `Session.retrieve(sessionId)`
5. If `status=complete, paymentStatus=paid` → marks as **PAID**
6. If `status=expired` → marks as **FAILED**

#### Payment Retry Flow
1. If previous payment FAILED or expired → customer calls `POST /api/payment/retry/{rideId}`
2. Validates eligibility (not already PAID/REFUNDED)
3. If PENDING and session still active → returns existing checkout URL
4. Otherwise creates a **new Stripe session** and new payment record

---

### 5.7 RATING & FEEDBACK (RATING-SERVICE) — Port 8085

**Purpose**: Allows customers to **rate drivers** and leave feedback after completed rides.

#### Database: `ratings` table

| Column | Type | Description |
|---|---|---|
| ratingId | Long (PK, auto) | Primary key |
| rideId | Long | Associated rideId |
| customerId | Long | Customer's userId |
| driverId | Long | Driver's userId |
| stars | int | Rating 1–5 stars |
| feedback | String | Text feedback (optional) |
| createdAt | LocalDateTime | Rating creation time |

#### Feign Dependencies
- Calls `RIDE-SERVICE` via `RideClient` → verifies ride is COMPLETED and customer took this ride
- Calls `AUTH-SERVICE` via `UserClient` → fetches customer/driver names for responses

#### API Endpoints

| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/api/ratings` | CUSTOMER | Give rating (stars + feedback) for a ride |
| GET | `/api/ratings/driver/{driverId}` | Any | Get all ratings for a driver |
| GET | `/api/ratings/driver/{driverId}/average` | Any | Get driver's average star rating |
| GET | `/api/ratings/my` | CUSTOMER | Get all ratings given by logged-in customer |

#### Rating Flow
1. Customer calls `POST /api/ratings` with `{rideId, driverId, stars, feedback}`
2. **Duplicate check** — customer can only rate a ride once
3. **Verifies ride is COMPLETED** via Feign → Ride Service
4. **Verifies customer actually took this ride** (ride.userId == customerId)
5. Saves rating → returns response with customer/driver names (fetched via Feign → Auth Service)

---

## 6. Inter-Service Communication Map

```
┌──────────────────────────────────────────────────────────────────────┐
│                    FEIGN CLIENT DEPENDENCY GRAPH                     │
├──────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  RIDE-SERVICE ─────────────────────▶ AUTH-SERVICE                    │
│       │          (getUserByEmail,         ▲                          │
│       │           getUserById)            │                          │
│       │                                   │                          │
│       │                          DRIVER-SERVICE                      │
│       │                          (getUserById)                       │
│       │                                   │                          │
│       │                                   │                          │
│  PAYMENT-SERVICE ─────────────────▶ AUTH-SERVICE                    │
│       │              (getUserByEmail)                                │
│       │                                                              │
│       └─────────────────────────▶ RIDE-SERVICE                      │
│                  (getRideDetailsById)                                │
│                                                                      │
│  RATING-SERVICE ──────────────────▶ AUTH-SERVICE                    │
│       │              (getUserById)                                   │
│       │                                                              │
│       └─────────────────────────▶ RIDE-SERVICE                      │
│                  (getRideById)                                       │
└──────────────────────────────────────────────────────────────────────┘
```

**AUTH-SERVICE** is the most called service — it's the **central identity provider** that all other services depend on for user information.

---

## 7. Security Architecture — End to End

### Authentication Flow
```
┌──────────┐      1. POST /api/users/login        ┌──────────────┐
│  Client   │─────────────────────────────────────▶│ AUTH-SERVICE  │
│           │◀─────────────────────────────────────│ (generates JWT│
│           │      2. Returns {accessToken, ...}   │  + refresh)   │
└─────┬─────┘                                      └──────────────┘
      │
      │ 3. All subsequent requests include:
      │    Authorization: Bearer <accessToken>
      ▼
┌──────────────┐  4. Validates JWT         ┌─────────────────┐
│  API GATEWAY  │─────────────────────────▶│ Downstream Svc  │
│  (port 9090)  │  Injects headers:        │ Reads headers:  │
│               │  X-User-Id: 1            │ X-User-Id       │
│               │  X-User-Role: CUSTOMER   │ X-User-Role     │
│               │  X-User-Email: a@b.com   │ X-User-Email    │
└──────────────┘                           └─────────────────┘
```

### Security at Each Layer

| Layer | Mechanism |
|---|---|
| **Client → Gateway** | JWT Bearer token in Authorization header |
| **Gateway** | `JwtAuthFilter` validates JWT, extracts claims, injects `X-User-*` headers |
| **Gateway → Service** | Trusted headers (`X-User-Id`, `X-User-Role`, `X-User-Email`) |
| **Service Security** | `SecurityConfig` reads headers → creates `SecurityContext` → `@PreAuthorize` checks roles |
| **Service → Service (Feign)** | `FeignClientConfig` intercepts outgoing Feign calls and **forwards the same headers** |

### Role-Based Access Summary

| Endpoint Category | CUSTOMER | DRIVER | ADMIN |
|---|---|---|---|
| Register / Login | ✅ | ✅ | ✅ |
| Book ride | ✅ | ❌ | ❌ |
| Accept/update ride | ❌ | ✅ | ❌ |
| Assign driver | ❌ | ❌ | ✅ |
| Cancel ride | ✅ | ❌ | ❌ |
| Create driver profile | ❌ | ✅ | ❌ |
| Get all drivers | ❌ | ❌ | ✅ |
| Make payment | ✅ | ❌ | ❌ |
| Refund payment | ❌ | ❌ | ✅ |
| Give rating | ✅ | ❌ | ❌ |

---

## 8. Database Architecture

Each microservice has its own **isolated MySQL database** (Database-per-Service pattern):

```
MySQL Server (localhost:3306)
├── user_mgmt          ← AUTH-SERVICE
│   ├── users
│   ├── refresh_tokens
│   └── password_reset_tokens
├── driver_service     ← DRIVER-SERVICE
│   └── drivers (with embedded vehicle)
├── ride_service       ← RIDE-SERVICE
│   └── rides
├── payment_service    ← PAYMENT-SERVICE
│   └── payments
└── rating_service     ← RATING-SERVICE
    └── ratings
```

All services use `spring.jpa.hibernate.ddl-auto=update` — Hibernate auto-creates/updates tables on startup.

---

## 9. Complete End-to-End User Journey

Here is the **complete happy path** of how a customer books a cab, pays, and rates the driver:

### Step 1: User Registration
```
Customer → POST /api/users/register
{
  "name": "John",
  "email": "john@mail.com",
  "password": "John@123",
  "phone": "9876543210",
  "role": "CUSTOMER"
}
→ "User registered successfully!"
```

### Step 2: Driver Registration + Profile
```
Driver → POST /api/users/register
{ "name": "Ravi", "email": "ravi@mail.com", "password": "Ravi@123", "role": "DRIVER" }

Driver → POST /api/users/login → Gets JWT

Driver → POST /api/drivers/profile (with JWT)
{
  "licenseNumber": "TN-1234567890",
  "vehicle": { "vehicleNumber": "TN01AB1234", "model": "Swift Dzire", "type": "Sedan" }
}

Driver → PUT /api/drivers/status?status=AVAILABLE
```

### Step 3: Customer Login
```
Customer → POST /api/users/login
{ "email": "john@mail.com", "password": "John@123" }
→ { "accessToken": "eyJhb...", "refreshToken": "uuid-...", "role": "CUSTOMER" }
```

### Step 4: Book a Ride
```
Customer → POST /api/rides/book (with JWT)
{ "pickupLocation": "MG Road, Chennai", "dropoffLocation": "T Nagar, Chennai" }
→ { "rideId": 1, "fare": 242.00, "status": "REQUESTED", ... }
```

### Step 5: Driver Accepts the Ride
```
Driver → GET /api/rides/available → sees ride #1
Driver → PUT /api/rides/accept/1 (with JWT)
→ { "rideId": 1, "driverId": 2, "status": "ACCEPTED", ... }
```

### Step 6: Driver Starts the Trip
```
Driver → PUT /api/rides/status/1 (with JWT)
{ "status": "IN_PROGRESS" }
→ { "rideId": 1, "status": "IN_PROGRESS", ... }
```

### Step 7: Driver Completes the Trip
```
Driver → PUT /api/rides/status/1 (with JWT)
{ "status": "COMPLETED" }
→ { "rideId": 1, "status": "COMPLETED", ... }
```

### Step 8: Customer Pays via Stripe
```
Customer → POST /api/payment/checkout (with JWT)
{ "rideId": 1, "userId": 1, "amount": 24200, "method": "CARD", "currency": "INR" }
→ { "sessionId": "cs_test_...", "checkoutUrl": "https://checkout.stripe.com/..." }

Customer browser → redirected to Stripe → enters card → pays
Stripe → redirects to /public/success/1
```

### Step 9: Verify Payment
```
Customer → POST /api/payment/verify/1 (with JWT)
→ { "paymentId": "uuid", "status": "PAID", "amount": 24200, ... }
```

### Step 10: Get Receipt
```
Customer → GET /api/payment/receipt/1 (with JWT)
→ { "paymentId": "uuid", "status": "PAID", "amount": 24200, "currency": "INR", ... }
```

### Step 11: Rate the Driver
```
Customer → POST /api/ratings (with JWT)
{ "rideId": 1, "driverId": 2, "stars": 5, "feedback": "Excellent ride!" }
→ { "ratingId": 1, "customerName": "John", "driverName": "Ravi", "stars": 5, ... }
```

---

## 10. Application Startup Order

The services must be started in this order:

```
1. Service Registry (Eureka Server) — Port 8761
   ↓ (must be up first so other services can register)

2. API Gateway — Port 9090
   ↓ (registers with Eureka, starts routing)

3. User Management (AUTH-SERVICE) — Port 8081
   ↓ (seeds admin user, all other services depend on it)

4. Driver Management (DRIVER-SERVICE) — Port 8082
   ↓ (depends on AUTH-SERVICE for user verification)

5. Ride Booking (RIDE-SERVICE) — Port 8083
   ↓ (depends on AUTH-SERVICE)

6. Payment Service — Port 8084
   ↓ (depends on AUTH-SERVICE + RIDE-SERVICE + Stripe)

7. Rating & Feedback (RATING-SERVICE) — Port 8085
   (depends on AUTH-SERVICE + RIDE-SERVICE)
```

---

## 11. Cross-Cutting Concerns

### Swagger / OpenAPI
Every service exposes:
- `/api-docs` — JSON API specification
- `/swagger-ui.html` — Interactive API testing UI

### Spring Actuator
Every service exposes monitoring endpoints:
- `/actuator/health` — service health status
- `/actuator/info` — app name, version, description
- `/actuator/metrics` — JVM metrics, HTTP stats
- `/actuator/beans` — all Spring beans
- `/actuator/mappings` — all request mappings

### Logging
- All services use `@Slf4j` (Lombok) for structured logging
- Payment and Ride services write to log files: `logs/payment-service.log`, `logs/ride-service.log`
- Log levels configured per service (DEBUG for business logic, INFO for root)

### Error Handling
Each service has:
- Custom exceptions (e.g., `InvalidPaymentException`, `RideNotFoundException`, `UserAlreadyExistsException`)
- `@RestControllerAdvice` / `GlobalExceptionHandler` for consistent error responses
- Feign error handling (404, 401, 503) with user-friendly messages

### Secrets Management
- User Management + Ride Booking: environment variables (`${DB_URL}`, `${JWT_SECRET}`, etc.)
- Payment Service: `.env` file loaded via `dotenv-java` at startup (for Stripe keys)
- API Gateway: `jwt.secret` in properties (shared with Auth Service)

---

## 12. Key Design Patterns Used

| Pattern | Where | Purpose |
|---|---|---|
| **Microservices Architecture** | Entire project | Independent, deployable services |
| **API Gateway** | ApiGateway | Single entry point, cross-cutting concerns |
| **Service Registry** | Eureka | Dynamic service discovery |
| **Database per Service** | All services | Loose coupling, independent scaling |
| **Client-side Discovery** | Feign + Eureka | Services discover each other via registry |
| **JWT Authentication** | Gateway + Auth | Stateless, scalable auth |
| **Builder Pattern** | Entities, DTOs | Clean object construction (Lombok @Builder) |
| **DTO Pattern** | All services | Separate internal model from API contract |
| **Repository Pattern** | All services | Spring Data JPA abstractions |
| **Strategy Pattern** | StripeSessionFetcher | Abstraction for testability |
| **State Machine** | Ride status transitions | Controlled ride lifecycle |
| **Idempotency Guard** | Payment Service | Prevent duplicate payments |
| **Circuit Breaker (potential)** | Feign calls | Graceful degradation |

---

## 13. Project Structure Summary

```
CabBookingManagementSystem/
├── pom.xml                          ← Parent POM (multi-module)
├── ServiceRegistry/                 ← Eureka Server (Port 8761)
├── ApiGateway/                      ← Spring Cloud Gateway (Port 9090)
│   └── JwtAuthFilter.java          ← JWT validation + header injection
├── UserManagement/                  ← AUTH-SERVICE (Port 8081)
│   ├── AuthController.java          ← Register, Login, Password Reset
│   ├── AuthService.java             ← Business logic
│   ├── JwtUtils.java                ← JWT generation + validation
│   ├── EmailService.java            ← Password reset emails (SMTP)
│   └── DataSeeder.java              ← Seeds admin on startup
├── DriverManagement/                ← DRIVER-SERVICE (Port 8082)
│   ├── DriverController.java        ← Profile CRUD, status update
│   ├── DriverService.java           ← Business logic
│   └── UserClient.java              ← Feign → AUTH-SERVICE
├── RideBooking/                     ← RIDE-SERVICE (Port 8083)
│   ├── RideController.java          ← Book, accept, update, cancel
│   ├── RideService.java             ← Ride lifecycle + state machine
│   ├── FareCalculationService.java  ← Simulated fare calculation
│   └── AuthServiceClient.java       ← Feign → AUTH-SERVICE
├── PaymentService/                  ← PAYMENT-SERVICE (Port 8084)
│   ├── PaymentController.java       ← Checkout, verify, receipt, retry
│   ├── PaymentServiceImpl.java      ← Stripe integration + business logic
│   ├── StripeConfig.java            ← Stripe API key setup
│   ├── AuthServiceClient.java       ← Feign → AUTH-SERVICE
│   └── RideBookingServiceClient.java← Feign → RIDE-SERVICE
└── RatingFeedback/                  ← RATING-SERVICE (Port 8085)
    ├── RatingController.java        ← Give rating, get ratings
    ├── RatingService.java           ← Validation + business logic
    ├── RideClient.java              ← Feign → RIDE-SERVICE
    └── UserClient.java              ← Feign → AUTH-SERVICE
```

