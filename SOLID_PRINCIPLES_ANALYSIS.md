# SOLID Principles Analysis — Payment Service Module

## Overview
The Payment Service module demonstrates excellent application of SOLID design principles. This document provides a detailed breakdown of how each principle is implemented with code examples and architectural benefits.

---

## 1. Single Responsibility Principle (SRP)

**Definition**: A class should have only one reason to change. Each class should have a single, well-defined responsibility.

### Implementation in Payment Service:

#### 1.1 **StripeSessionFetcher Interface & StripeSessionFetcherImpl**
```java
// StripeSessionFetcher.java - INTERFACE
@Component
public interface StripeSessionFetcher {
    Session fetch(String sessionId) throws StripeException;
}

// StripeSessionFetcherImpl.java - IMPLEMENTATION
@Component
public class StripeSessionFetcherImpl implements StripeSessionFetcher {
    @Override
    public Session fetch(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }
}
```

**Responsibility**: `StripeSessionFetcherImpl` has **ONE** responsibility — fetch Stripe session from Stripe API.
- **Why SRP**: Separated from business logic, payment persistence, validation, etc.
- **Benefit**: Easy to mock for unit testing; can replace with different implementation if needed

---

#### 1.2 **RideValidator Component**
```java
@Component
public class RideValidator {
    private final RideBookingServiceClient rideBookingServiceClient;

    public RideValidator(RideBookingServiceClient rideBookingServiceClient) {
        this.rideBookingServiceClient = rideBookingServiceClient;
    }

    public void validateRide(Long rideId, Long userId) {
        RideResponseDto ride = rideBookingServiceClient.getRideDetailsById(rideId);
        
        if(ride.getUserId() != null && !ride.getUserId().equals(userId)) {
            throw new InvalidPaymentException(
                    "User is not authorized to make payment for this ride",
                    HttpStatus.FORBIDDEN,
                    "UNAUTHORIZED_PAYMENT_ATTEMPT"
            );
        }

        if (!(ride.getStatus() == RideStatus.COMPLETED || ride.getStatus() == RideStatus.IN_PROGRESS)) {
            throw new InvalidPaymentException(
                    "Payment can only be initiated for IN_PROGRESS or COMPLETED rides",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_RIDE_STATUS"
            );
        }
    }
}
```

**Responsibility**: `RideValidator` has **ONE** responsibility — validate ride eligibility for payment.
- **Why SRP**: 
  - Does NOT handle payment creation
  - Does NOT handle Stripe calls
  - Does NOT handle persistence
  - Only responsible for validation logic
- **Benefit**: Validates from multiple places (checkout, retry, etc.) without duplication

---

#### 1.3 **PaymentRepository Interface**
```java
@Repository
public interface PaymentRepository extends JpaRepository<Payment, String> {
    boolean existsByRideId(Long rideId);
    Optional<Payment> findTopByRideIdAndUserIdOrderByTimestampDesc(Long rideId, Long userId);
}
```

**Responsibility**: `PaymentRepository` has **ONE** responsibility — data access for Payment entities.
- **Why SRP**: Abstracted via Spring Data JPA; no business logic here
- **Benefit**: Can switch database vendors; Spring handles implementation

---

#### 1.4 **PaymentController**
```java
@RestController
@RequestMapping("/api/payment")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponseDto> checkout(
            @Valid @RequestBody PaymentRequestDto request,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping("/receipt/{rideId}")
    public ResponseEntity<PaymentResponseDto> paymentReceipt(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") Long userId
    ) {
        PaymentResponseDto response = paymentService.getReceiptByRideId(rideId, userId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
```

**Responsibility**: `PaymentController` has **ONE** responsibility — HTTP request/response handling.
- **Why SRP**: 
  - Does NOT contain business logic
  - Does NOT handle validation (delegated to RideValidator and @Valid)
  - Does NOT handle persistence (delegated to PaymentService)
  - Only handles HTTP concerns (status codes, mapping, annotations)
- **Benefit**: Easy to test endpoints; business logic changes don't affect routes

---

#### 1.5 **GlobalExceptionHandler**
```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidPaymentException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidPayment(
            InvalidPaymentException ex,
            HttpServletRequest request
    ) {
        HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.BAD_REQUEST;
        String errorCode = ex.getErrorCode() != null ? ex.getErrorCode() : "PAYMENT_ERROR";
        log.warn("InvalidPaymentException: [{}] {} — path={}", errorCode, ex.getMessage(), request.getRequestURI());
        return buildError(status, errorCode, ex.getMessage(), request);
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponseDto> handleFeignException(
            FeignException ex,
            HttpServletRequest request
    ) {
        log.error("FeignException: status={}, message={} — path={}", ex.status(), ex.getMessage(), request.getRequestURI());
        return buildError(HttpStatus.BAD_GATEWAY, "DOWNSTREAM_ERROR", 
                "An error occurred while communicating with a downstream service: " + ex.getMessage(), request);
    }

    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ErrorResponseDto> handleStripeException(
            StripeException ex,
            HttpServletRequest request
    ) {
        log.error("Stripe error: [{}] {} — path={}", ex.getCode(), ex.getMessage(), request.getRequestURI());
        return buildError(HttpStatus.BAD_GATEWAY, "STRIPE_ERROR", 
                "Payment gateway error: " + ex.getMessage(), request);
    }
}
```

**Responsibility**: `GlobalExceptionHandler` has **ONE** responsibility — centralized exception handling and error response formatting.
- **Why SRP**: All error responses are standardized in one place
- **Benefit**: Consistent error responses; easy to audit logging

---

#### **SRP Summary for Payment Service**:

| Class/Component | Single Responsibility |
|---|---|
| `StripeSessionFetcherImpl` | Fetch Stripe session |
| `RideValidator` | Validate ride eligibility |
| `PaymentRepository` | Data access for payments |
| `PaymentController` | Handle HTTP requests/responses |
| `PaymentServiceImpl` | Orchestrate payment operations |
| `GlobalExceptionHandler` | Handle exceptions and format errors |
| `StripeConfig` | Configure Stripe API key |
| `SecurityConfig` | Configure security filters |

---

## 2. Open/Closed Principle (OCP)

**Definition**: Software entities (classes, modules, functions) should be **open for extension** but **closed for modification**.

### Implementation in Payment Service:

#### 2.1 **Stripe Abstraction via Interface**

```java
// CLOSED for modification — don't change existing behavior
@Component
public interface StripeSessionFetcher {
    Session fetch(String sessionId) throws StripeException;
}

// OPEN for extension — can create different implementations
@Component
public class StripeSessionFetcherImpl implements StripeSessionFetcher {
    @Override
    public Session fetch(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }
}

// Future: Can easily add MockStripeSessionFetcher for testing
// Or RealStripeSessionFetcherWithRetry that implements retry logic
```

**Architecture**:
```
PaymentServiceImpl (closed for modification)
    └─→ depends on StripeSessionFetcher interface (abstraction)
        └─→ StripeSessionFetcherImpl (current implementation)
        └─→ MockStripeSessionFetcher (testing — extension)
        └─→ RealStripeSessionFetcherWithRetry (future — extension)
```

**Why OCP**:
- `PaymentServiceImpl` does NOT change when adding new Stripe implementations
- New implementations are added as separate classes that extend the interface
- Existing code is "closed for modification"

**Benefit**: 
```java
// In PaymentServiceImpl:
Session session = stripeSessionFetcher.fetch(payment.getStripeSessionId());
// ^ This line works with ANY implementation of StripeSessionFetcher
// No modification needed when switching implementations
```

---

#### 2.2 **PaymentService Interface (High-Level Abstraction)**

```java
// INTERFACE — closed for modification, open for extension
public interface PaymentService {
    StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException;
    PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException;
    PaymentResponseDto getReceiptByRideId(Long rideId, Long userId);
    PaymentResponseDto getPaymentStatus(Long rideId, Long userId);
    StripeCheckoutResponseDto retryPayment(Long rideId, Long userId) throws StripeException;
}

// IMPLEMENTATION — can be extended
@Service
public class PaymentServiceImpl implements PaymentService {
    // Current Stripe-specific implementation
}

// FUTURE: Can create alternative implementations without touching existing code
// public class PaymentpalPaymentServiceImpl implements PaymentService { ... }
// public class RazorpayPaymentServiceImpl implements PaymentService { ... }
```

**Architecture**:
```
PaymentController (closed for modification)
    └─→ depends on PaymentService interface (abstraction)
        └─→ PaymentServiceImpl (current Stripe implementation)
        └─→ PayPalPaymentServiceImpl (future — extension)
        └─→ RazorpayPaymentServiceImpl (future — extension)
```

**Code Example — Controller needs NO changes**:
```java
@RestController
public class PaymentController {
    // This can work with ANY PaymentService implementation
    private final PaymentService paymentService;
    
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService; // Works with any impl
    }

    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponseDto> checkout(
            @Valid @RequestBody PaymentRequestDto request,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        // This call works the same regardless of payment provider
        StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
```

---

#### 2.3 **Exception Hierarchy for Extension**

```java
// BASE exception — closed for modification
@Getter
public class InvalidPaymentException extends RuntimeException {
    private HttpStatus httpStatus;
    private String errorCode;

    public InvalidPaymentException(String message, HttpStatus httpStatus, String errorCode) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }
}

// GlobalExceptionHandler — closed for modification
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(InvalidPaymentException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidPayment(
            InvalidPaymentException ex,
            HttpServletRequest request
    ) {
        // Generic handling for ANY InvalidPaymentException subclass
        return buildError(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ErrorResponseDto> handleStripeException(
            StripeException ex,
            HttpServletRequest request
    ) {
        // Can handle multiple StripeException types
        return buildError(HttpStatus.BAD_GATEWAY, "STRIPE_ERROR", 
                "Payment gateway error: " + ex.getMessage(), request);
    }
}

// FUTURE: Can extend InvalidPaymentException without changing handler
// public class DuplicatePaymentException extends InvalidPaymentException { ... }
// public class PaymentTimeoutException extends InvalidPaymentException { ... }
// ^ Handler automatically works with these without modification!
```

---

#### **OCP Summary**:

| Component | Closed To | Open To |
|---|---|---|
| `StripeSessionFetcherImpl` | Stripe API specifics | Alternative implementations |
| `PaymentServiceImpl` | Stripe-only logic | Other payment providers |
| `PaymentController` | Payment logic | Different PaymentService impls |
| `GlobalExceptionHandler` | Exception structure | New exception subclasses |
| `PaymentRepository` | Query structure | Different databases |

---

## 3. Liskov Substitution Principle (LSP)

**Definition**: Objects of a superclass should be replaceable with objects of its subclasses without breaking the application.

### Implementation in Payment Service:

#### 3.1 **StripeSessionFetcher Substitutability**

```java
// INTERFACE contract
public interface StripeSessionFetcher {
    Session fetch(String sessionId) throws StripeException;
}

// IMPLEMENTATION 1 — Production
@Component
public class StripeSessionFetcherImpl implements StripeSessionFetcher {
    @Override
    public Session fetch(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }
}

// IMPLEMENTATION 2 — Testing version (LSP-compliant)
public class MockStripeSessionFetcher implements StripeSessionFetcher {
    @Override
    public Session fetch(String sessionId) throws StripeException {
        // Returns same type, same contract — can substitute transparently
        Session mockSession = new Session();
        mockSession.setId(sessionId);
        mockSession.setStatus("complete");
        mockSession.setPaymentStatus("paid");
        return mockSession; // Same return type, same behavior expected
    }
}
```

**Test Code — Substitution in action**:
```java
@Test
public void testPaymentVerification() {
    // SUBSTITUTION: MockStripeSessionFetcher replaces StripeSessionFetcherImpl
    StripeSessionFetcher stripeSessionFetcher = new MockStripeSessionFetcher();
    PaymentService paymentService = new PaymentServiceImpl(paymentRepository, stripeSessionFetcher, rideValidator);
    
    // Code works identically with ANY implementation
    PaymentResponseDto response = paymentService.verifyPaymentByPolling(1L, 1L);
    
    // Same interface contract fulfilled — LSP maintained
    assertEquals(PaymentStatus.PAID, response.getStatus());
}
```

**Why LSP**: Client code depends on contract, not implementation:
```java
// PaymentServiceImpl
public PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException {
    // This works with ANY StripeSessionFetcher implementation
    Session session = stripeSessionFetcher.fetch(payment.getStripeSessionId());
    
    // ^ Returns Session, throws StripeException — contract guaranteed
    // Doesn't matter if it's real Stripe or mock
}
```

---

#### 3.2 **PaymentService Interface Substitutability**

```java
// All implementations honor the same contract
public interface PaymentService {
    StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException;
    PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException;
    // ... other methods
}

// Implementation 1 — Stripe
@Service
public class PaymentServiceImpl implements PaymentService {
    @Override
    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException {
        // Stripe-specific logic
        Session session = Session.create(params);
        return new StripeCheckoutResponseDto(session.getId(), session.getUrl());
    }
}

// Implementation 2 — PayPal (future, LSP-compliant)
@Service
public class PayPalPaymentServiceImpl implements PaymentService {
    @Override
    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException {
        // PayPal-specific logic, but same return type
        String paypalSessionId = createPayPalSession(request);
        return new StripeCheckoutResponseDto(paypalSessionId, paypalCheckoutUrl);
        // ^ Same DTO returned, same contract honored
    }
}

// Controller doesn't care which implementation — LSP ensures correctness
@RestController
public class PaymentController {
    private final PaymentService paymentService; // Works with ANY impl
    
    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponseDto> checkout(
            @Valid @RequestBody PaymentRequestDto request,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
        // ^ Contract honored by ALL implementations
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
```

**Why LSP is maintained**:
- All implementations return same types (`StripeCheckoutResponseDto`, `PaymentResponseDto`)
- All throw same exceptions (`StripeException`)
- All follow same state transitions (PENDING → PAID/FAILED)

---

#### 3.3 **Exception Hierarchy LSP**

```java
@Getter
public class InvalidPaymentException extends RuntimeException {
    private HttpStatus httpStatus;
    private String errorCode;

    public InvalidPaymentException(String message, HttpStatus httpStatus, String errorCode) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }
}

// Handler can use ANY subclass without change
@ExceptionHandler(InvalidPaymentException.class)
public ResponseEntity<ErrorResponseDto> handleInvalidPayment(
        InvalidPaymentException ex, // Accepts ANY subclass
        HttpServletRequest request
) {
    HttpStatus status = ex.getHttpStatus(); // Common contract
    String errorCode = ex.getErrorCode();   // Common contract
    log.warn("InvalidPaymentException: [{}] {}", errorCode, ex.getMessage());
    return buildError(status, errorCode, ex.getMessage(), request);
}
```

**Future code — LSP-compliant**:
```java
// New exception subclasses (LSP-compliant)
public class DuplicatePaymentException extends InvalidPaymentException {
    public DuplicatePaymentException() {
        super("Payment already initiated for this ride", HttpStatus.CONFLICT, "DUPLICATE_PAYMENT");
    }
}

public class PaymentTimeoutException extends InvalidPaymentException {
    public PaymentTimeoutException() {
        super("Payment processing timed out", HttpStatus.GATEWAY_TIMEOUT, "PAYMENT_TIMEOUT");
    }
}

// Handler works with these WITHOUT modification — LSP maintained
throw new DuplicatePaymentException(); // Caught by existing handler
throw new PaymentTimeoutException();   // Caught by existing handler
```

---

#### **LSP Summary**:

| Abstraction | Substitutable Implementations | Contract |
|---|---|---|
| `StripeSessionFetcher` | Real, Mock, Retry-enabled | `fetch(id) → Session` |
| `PaymentService` | Stripe, PayPal, Razorpay | Create/verify/receipt/retry |
| `InvalidPaymentException` | Duplicate, Timeout, Unauthorized | `httpStatus`, `errorCode` |
| `JpaRepository` | MySQL, PostgreSQL, H2 | Standard CRUD + custom queries |

---

## 4. Interface Segregation Principle (ISP)

**Definition**: Clients should not be forced to depend on methods they don't use. Interfaces should be client-specific, not general-purpose.

### Implementation in Payment Service:

#### 4.1 **Focused PaymentService Interface**

```java
// ✅ GOOD — Segregated interface, only payment operations
public interface PaymentService {
    StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException;
    PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException;
    PaymentResponseDto getReceiptByRideId(Long rideId, Long userId);
    PaymentResponseDto getPaymentStatus(Long rideId, Long userId);
    StripeCheckoutResponseDto retryPayment(Long rideId, Long userId) throws StripeException;
}

// ❌ BAD — Fat interface (NOT used in this project, but anti-pattern)
// public interface PaymentAndRideService {
//     StripeCheckoutResponseDto createCheckoutSession(...); // Payment
//     PaymentResponseDto verifyPaymentByPolling(...);       // Payment
//     RideResponseDto getRideById(Long rideId);             // Ride (not payment!)
//     void updateRideStatus(Long rideId, RideStatus status); // Ride (not payment!)
//     DriverResponseDto getDriver(Long driverId);           // Driver (not payment!)
// }
```

**Why ISP**:
- `PaymentService` contains ONLY payment-related operations
- Clients (like `PaymentController`) don't depend on unrelated methods
- Each method is cohesive and focused

**Usage Example**:
```java
@RestController
public class PaymentController {
    private final PaymentService paymentService; // Depends ONLY on payment operations
    
    // Can use all methods in PaymentService interface
    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponseDto> checkout(...) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.createCheckoutSession(request, userId));
    }
    
    // No unnecessary dependency on ride or driver operations
}
```

---

#### 4.2 **Specialized Feign Clients (ISP in Action)**

```java
// ✅ FOCUSED — RideBookingServiceClient only exposes ride operations
@FeignClient(name = "RIDE-SERVICE")
public interface RideBookingServiceClient {
    @GetMapping("/api/rides/{rideId}")
    RideResponseDto getRideDetailsById(@PathVariable Long rideId);
}

// ❌ FAT INTERFACE (NOT used in this project):
// @FeignClient(name = "RIDE-SERVICE")
// public interface RideServiceClient {
//     RideResponseDto getRideDetailsById(Long rideId);     // Ride
//     DriverResponseDto getDriverInfo(Long driverId);      // Driver (ISP violation!)
//     PaymentResponseDto getPayment(Long paymentId);       // Payment (ISP violation!)
//     RatingResponseDto getRating(Long rideId);            // Rating (ISP violation!)
// }
```

**Why ISP**:
- `PaymentServiceImpl` only depends on methods it actually uses: `getRideDetailsById()`
- Other methods (hypothetical driver, payment, rating operations) are NOT exposed
- Client is not forced to implement/depend on unrelated operations

**Payment Service dependency**:
```java
@Service
public class PaymentServiceImpl implements PaymentService {
    private final RideBookingServiceClient rideBookingServiceClient;
    
    // Uses ONLY this method from RideBookingServiceClient
    public void validateRide(Long rideId, Long userId) {
        RideResponseDto ride = rideBookingServiceClient.getRideDetailsById(rideId);
        // ...
    }
    
    // Never calls other hypothetical methods:
    // rideBookingServiceClient.getDriverInfo() — NOT used!
    // rideBookingServiceClient.getPayment()    — NOT used!
}
```

---

#### 4.3 **Validation Segregation**

```java
// ✅ FOCUSED — RideValidator only validates rides
@Component
public class RideValidator {
    private final RideBookingServiceClient rideBookingServiceClient;

    public void validateRide(Long rideId, Long userId) {
        RideResponseDto ride = rideBookingServiceClient.getRideDetailsById(rideId);
        
        // Authorization validation
        if(ride.getUserId() != null && !ride.getUserId().equals(userId)) {
            throw new InvalidPaymentException(...);
        }
        
        // Status validation
        if (!(ride.getStatus() == RideStatus.COMPLETED || ride.getStatus() == RideStatus.IN_PROGRESS)) {
            throw new InvalidPaymentException(...);
        }
    }
}

// ❌ FAT VALIDATOR (NOT used in this project):
// @Component
// public class PaymentValidator {
//     public void validateRide(Long rideId, Long userId) { ... }
//     public void validatePaymentAmount(Long amount) { ... }
//     public void validateUser(Long userId) { ... }
//     public void validateDriver(Long driverId) { ... }    // NOT payment-related!
//     public void validateRating(int stars) { ... }        // NOT payment-related!
// }
```

**Why ISP**:
- `RideValidator` has single focus — ride validation for payments
- Clients use ONLY the one method they need: `validateRide()`
- Not bloated with unrelated validations

**Usage**:
```java
@Service
public class PaymentServiceImpl implements PaymentService {
    private final RideValidator rideValidator;

    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException {
        // Uses ONLY this method
        rideValidator.validateRide(request.getRideId(), userId);
        // ...
    }

    // Never needs validateUser(), validateDriver(), validateRating()
    // — client is NOT forced to depend on them!
}
```

---

#### 4.4 **Repository Interface (Minimal API)**

```java
// ✅ FOCUSED — Only payment-specific queries
@Repository
public interface PaymentRepository extends JpaRepository<Payment, String> {
    boolean existsByRideId(Long rideId);
    Optional<Payment> findTopByRideIdAndUserIdOrderByTimestampDesc(Long rideId, Long userId);
}

// ❌ FAT REPOSITORY (NOT used in this project):
// @Repository
// public interface PaymentRepository extends JpaRepository<Payment, String> {
//     // Payment queries
//     boolean existsByRideId(Long rideId);
//     // Unrelated queries — ISP violation!
//     List<Ride> findAllRides();
//     List<Driver> findAllDrivers();
//     List<Payment> findAllPayments();
// }
```

**Why ISP**:
- `PaymentServiceImpl` depends on ONLY methods it needs
- Not forced to implement/depend on ride, driver operations
- Interface is client-specific (what PaymentService needs)

---

#### 4.5 **Exception Handler Segregation**

```java
// ✅ FOCUSED — GlobalExceptionHandler only handles exceptions
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(InvalidPaymentException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidPayment(...) { ... }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDto> handleValidationErrors(...) { ... }
    
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponseDto> handleFeignException(...) { ... }
    
    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ErrorResponseDto> handleStripeException(...) { ... }
}

// ❌ FAT HANDLER (NOT used in this project):
// @RestControllerAdvice
// public class CabBookingGlobalHandler {
//     @ExceptionHandler(PaymentException.class)
//     public ResponseEntity<ErrorResponseDto> handlePaymentException(...) { ... }
//     
//     @ExceptionHandler(RideException.class)
//     public ResponseEntity<ErrorResponseDto> handleRideException(...) { ... }
//     
//     @ExceptionHandler(DriverException.class)
//     public ResponseEntity<ErrorResponseDto> handleDriverException(...) { ... }
// }
```

**Why ISP**:
- Each exception handler is focused on relevant exceptions
- Clients (like Spring) don't depend on unrelated handlers
- Easy to maintain and extend

---

#### **ISP Summary — Segregated Interfaces**:

| Interface | Purpose | Methods | Clients |
|---|---|---|---|
| `PaymentService` | Payment operations | 5 methods | PaymentController |
| `StripeSessionFetcher` | Stripe session retrieval | 1 method | PaymentServiceImpl |
| `RideBookingServiceClient` | Ride data retrieval | 1 method | RideValidator, PaymentServiceImpl |
| `PaymentRepository` | Payment persistence | 2 custom methods | PaymentServiceImpl |
| `RideValidator` | Ride validation | 1 method | PaymentServiceImpl |

**Each client depends ONLY on the methods it needs — no bloated interfaces!**

---

## 5. Dependency Inversion Principle (DIP)

**Definition**: High-level modules should not depend on low-level modules. Both should depend on abstractions. Depend on abstractions, not on concrete implementations.

### Implementation in Payment Service:

#### 5.1 **PaymentServiceImpl — Depends on Abstractions**

```java
// ✅ DIP-compliant — PaymentServiceImpl depends on ABSTRACTIONS
@Service
public class PaymentServiceImpl implements PaymentService {
    // Abstraction 1 — Data access
    private final PaymentRepository paymentRepository; // Interface, not concrete class
    
    // Abstraction 2 — Stripe session retrieval
    private final StripeSessionFetcher stripeSessionFetcher; // Interface, not direct Stripe API calls
    
    // Abstraction 3 — Validation
    private final RideValidator rideValidator; // Component, can be mocked/substituted

    // Constructor injection — DIP in action
    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            StripeSessionFetcher stripeSessionFetcher,
            RideValidator rideValidator
    ) {
        this.paymentRepository = paymentRepository;
        this.stripeSessionFetcher = stripeSessionFetcher;
        this.rideValidator = rideValidator;
    }

    @Override
    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException {
        // Depends on abstraction — not concrete Stripe API directly
        rideValidator.validateRide(request.getRideId(), userId); // Abstraction
        Session session = createStripeSession(request, userId);   // Low-level detail
        persistPayment(request, userId, session.getId());        // Abstraction
        return new StripeCheckoutResponseDto(session.getId(), session.getUrl());
    }

    @Override
    public PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException {
        // Depends on abstraction
        Payment payment = paymentRepository // Abstraction
                .findTopByRideIdAndUserIdOrderByTimestampDesc(rideId, userId)
                .orElseThrow(...);

        if (payment.getStatus() == PaymentStatus.PAID) {
            return toResponse(payment);
        }

        // Depends on abstraction — not direct Stripe.Session.retrieve()
        Session session = stripeSessionFetcher.fetch(payment.getStripeSessionId()); // Abstraction

        Payment updatedPayment = updatePaymentFromStripe(
                payment.getPaymentId(),
                session.getStatus(),
                session.getPaymentStatus()
        );

        return toResponse(updatedPayment);
    }
}

// ❌ NON-DIP VERSION (what NOT to do):
// @Service
// public class BadPaymentService {
//     // Low-level module dependencies — BAD!
//     private PaymentDatabase paymentDatabase;     // Concrete class
//     private StripeAPIClient stripeAPI;           // Concrete class
//     private RideServiceHttpClient rideHttp;      // Concrete class
//
//     // Direct API calls — hard to test, hard to change
//     public void createPayment(PaymentRequest req) {
//         stripeAPI.callDirectly(...); // Tightly coupled to Stripe
//         paymentDatabase.save(...);   // Tightly coupled to DB impl
//         rideHttp.fetch(...);         // Tightly coupled to HTTP
//     }
// }
```

**Dependency Graph — DIP-Compliant**:
```
HIGH-LEVEL MODULE:
    PaymentServiceImpl
        ↓ depends on (abstractions)
        ├─ PaymentRepository (interface)  ← HIGH-LEVEL ABSTRACTION
        ├─ StripeSessionFetcher (interface) ← HIGH-LEVEL ABSTRACTION
        └─ RideValidator (component) ← HIGH-LEVEL ABSTRACTION
        
LOW-LEVEL MODULES:
    ├─ PaymentRepositoryImpl (Spring Data JPA) ← implements abstraction
    ├─ StripeSessionFetcherImpl ← implements abstraction
    └─ RideBookingServiceClient (Feign) ← implements abstraction
    
Both depend on abstractions → DIP maintained ✓
```

---

#### 5.2 **Constructor Injection — DIP in Action**

```java
// ✅ DIP — Inject abstractions via constructor
@RestController
@RequestMapping("/api/payment")
public class PaymentController {
    private final PaymentService paymentService; // Abstraction

    // Constructor injection
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService; // Depends on interface
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @PostMapping("/checkout")
    public ResponseEntity<StripeCheckoutResponseDto> checkout(
            @Valid @RequestBody PaymentRequestDto request,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        // Depends on abstraction
        StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // No direct dependency on PaymentServiceImpl — coupled to interface only!
}

// ❌ NON-DIP VERSION (what NOT to do):
// @RestController
// public class BadPaymentController {
//     // Direct dependency on concrete class — BAD!
//     private PaymentServiceImpl paymentService = new PaymentServiceImpl(); // Tightly coupled!
//
//     @PostMapping("/checkout")
//     public ResponseEntity checkout(...) {
//         // Hard to test, hard to change implementation
//         return ResponseEntity.ok(paymentService.createCheckoutSession(...));
//     }
// }
```

**Why This Is DIP**:
```
BEFORE (DIP violation):
    PaymentController → PaymentServiceImpl (concrete class)
                         ↓
                    PaymentRepository (concrete impl)
    Hard to test: Can't mock these!

AFTER (DIP-compliant):
    PaymentController → PaymentService (interface/abstraction)
                            ↑
                      PaymentServiceImpl (concrete impl)
    Easy to test: Inject mock implementation!
```

**Testing with DIP**:
```java
@Test
public void testPaymentCheckout() {
    // Can inject mock because depends on abstraction
    PaymentService mockPaymentService = mock(PaymentService.class);
    PaymentController controller = new PaymentController(mockPaymentService);
    
    when(mockPaymentService.createCheckoutSession(any(), any()))
            .thenReturn(new StripeCheckoutResponseDto("session123", "https://checkout.com"));
    
    // Test controller without touching real PaymentServiceImpl
}
```

---

#### 5.3 **RideValidator — Depends on Abstraction**

```java
// ✅ DIP — RideValidator depends on abstraction
@Component
public class RideValidator {
    // Depends on Feign abstraction, not concrete HTTP calls
    private final RideBookingServiceClient rideBookingServiceClient; // Abstraction

    public RideValidator(RideBookingServiceClient rideBookingServiceClient) {
        this.rideBookingServiceClient = rideBookingServiceClient;
    }

    public void validateRide(Long rideId, Long userId) {
        // Calls through abstraction
        RideResponseDto ride = rideBookingServiceClient.getRideDetailsById(rideId);
        // ...
    }
}

// ❌ NON-DIP VERSION (what NOT to do):
// @Component
// public class BadRideValidator {
//     private RestTemplate restTemplate; // Low-level module
//     private String rideServiceUrl = "http://localhost:8083"; // Hard-coded URL
//
//     public void validateRide(Long rideId, Long userId) {
//         // Direct HTTP call — tightly coupled!
//         String response = restTemplate.getForObject(
//             rideServiceUrl + "/api/rides/" + rideId, 
//             String.class
//         );
//     }
// }
```

---

#### 5.4 **StripeConfig — Configures Low-Level Dependencies**

```java
// ✅ DIP — Configuration class initializes low-level modules
@Configuration
public class StripeConfig {
    @Value("${stripe.secretKey}")
    private String secretKey;

    @PostConstruct
    public void init() {
        // Initializes low-level Stripe API
        Stripe.apiKey = secretKey;
        // High-level module (PaymentServiceImpl) never sees this
    }
}

// ✅ DIP — Factory returns abstraction to clients
@Component
public class StripeSessionFetcherImpl implements StripeSessionFetcher {
    @Override
    public Session fetch(String sessionId) throws StripeException {
        // Low-level Stripe API call wrapped
        return Session.retrieve(sessionId);
    }
}

// HIGH-LEVEL module gets abstraction:
@Service
public class PaymentServiceImpl implements PaymentService {
    private final StripeSessionFetcher stripeSessionFetcher; // Abstraction

    // Doesn't see StripeConfig, doesn't see direct Stripe.Session.retrieve()
    // Only depends on StripeSessionFetcher interface
}
```

**Dependency Injection Flow**:
```
Spring Container:
    1. Creates StripeConfig → initializes Stripe.apiKey (low-level)
    2. Creates StripeSessionFetcherImpl (implements interface)
    3. Injects StripeSessionFetcher → PaymentServiceImpl
    
Result:
    PaymentServiceImpl depends on StripeSessionFetcher (abstraction)
    Never aware of Stripe.apiKey initialization
    Can swap implementations easily
```

---

#### 5.5 **PaymentRepository — Abstraction Over JPA**

```java
// ✅ DIP — Spring Data JPA provides abstraction
@Repository
public interface PaymentRepository extends JpaRepository<Payment, String> {
    boolean existsByRideId(Long rideId);
    Optional<Payment> findTopByRideIdAndUserIdOrderByTimestampDesc(Long rideId, Long userId);
}

// HIGH-LEVEL module depends on abstraction
@Service
public class PaymentServiceImpl implements PaymentService {
    private final PaymentRepository paymentRepository; // Abstraction

    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) {
        // Calls through abstraction — doesn't know about MySQL, SQL, etc.
        if (paymentRepository.existsByRideId(request.getRideId())) {
            throw new InvalidPaymentException(...);
        }
        
        Payment payment = Payment.builder(...)
                .build();
        paymentRepository.save(payment); // Saves via abstraction
    }
}

// ❌ NON-DIP VERSION (what NOT to do):
// @Service
// public class BadPaymentService {
//     @Autowired
//     private DataSource dataSource; // Low-level dependency!
//
//     public void createPayment(Payment payment) {
//         // Direct SQL — tightly coupled to database!
//         try (Connection conn = dataSource.getConnection()) {
//             PreparedStatement stmt = conn.prepareStatement("INSERT INTO payments ...");
//             // Hard to test, hard to change database!
//         }
//     }
// }
```

---

#### 5.6 **Dependency Resolution — Spring Container**

```java
// Spring automatically creates proper dependency graph
@Configuration
public class PaymentServiceConfiguration {
    // Spring creates instances and injects them
    
    // When PaymentController is created:
    PaymentController controller = new PaymentController(
        paymentService // Spring provides PaymentServiceImpl instance
    );
    
    // When PaymentServiceImpl is created:
    PaymentServiceImpl service = new PaymentServiceImpl(
        paymentRepository,          // Spring Data JPA implementation
        stripeSessionFetcher,       // StripeSessionFetcherImpl
        rideValidator              // RideValidator instance
    );
    
    // When RideValidator is created:
    RideValidator validator = new RideValidator(
        rideBookingServiceClient   // Feign-generated client
    );
}
```

---

#### **DIP Summary — Dependency Graph**:

```
ABSTRACTION LAYER (what high-level modules depend on):
├── PaymentService (interface)
├── PaymentRepository (interface)
├── StripeSessionFetcher (interface)
├── RideBookingServiceClient (Feign interface)
└── RideValidator (component)

CONCRETE IMPLEMENTATIONS (low-level modules):
├── PaymentServiceImpl → PaymentService
├── Spring Data JPA → PaymentRepository
├── StripeSessionFetcherImpl → StripeSessionFetcher
├── Feign-generated proxy → RideBookingServiceClient
└── RideValidator impl

HIGH-LEVEL MODULES:
├── PaymentController → depends on PaymentService (abstraction)
└── PaymentServiceImpl → depends on PaymentRepository, StripeSessionFetcher, RideValidator (abstractions)
```

**Key Benefits**:
- ✅ Easy to mock for unit testing
- ✅ Easy to swap implementations
- ✅ Low coupling, high cohesion
- ✅ Follows Spring's dependency injection paradigm

---

## Summary — SOLID Principles in Payment Service

| Principle | Implementation | Benefit |
|---|---|---|
| **SRP** | Each class has single responsibility (Validator, Repository, Controller, etc.) | Easy to test, maintain, change |
| **OCP** | Abstractions (PaymentService, StripeSessionFetcher) allow extension without modification | Support multiple payment providers |
| **LSP** | Implementations honor interface contracts; can substitute freely | Polymorphism works correctly |
| **ISP** | Minimal focused interfaces (only relevant methods per client) | Clients don't depend on unneeded code |
| **DIP** | Depend on abstractions (interfaces), not concrete classes | Loose coupling, easy testing with mocks |

### Architecture Diagram:

```
┌─────────────────────────────────────────────────┐
│         PAYMENT SERVICE ARCHITECTURE             │
├─────────────────────────────────────────────────┤
│                                                 │
│  ┌────────────────────────────────────────┐   │
│  │   PaymentController (HTTP Layer)       │   │
│  │  - Request/Response handling (SRP)     │   │
│  │  - Depends on PaymentService (DIP)     │   │
│  └────────────┬─────────────────────────┘   │
│               │ depends on (interface)       │
│               ▼                               │
│  ┌────────────────────────────────────────┐   │
│  │   PaymentService (Interface) — (OCP)   │   │
│  │  - Abstraction layer                   │   │
│  │  - Allows multiple implementations      │   │
│  │  - Focused, segregated (ISP)            │   │
│  └────────────┬─────────────────────────┘   │
│               │ implemented by                │
│               ▼                               │
│  ┌────────────────────────────────────────┐   │
│  │ PaymentServiceImpl (Business Logic)     │   │
│  │ - Orchestrates payment operations      │   │
│  │ - Single Responsibility (SRP)          │   │
│  │ - Depends on abstractions (DIP):       │   │
│  │   • PaymentRepository (interface)      │   │
│  │   • StripeSessionFetcher (interface)   │   │
│  │   • RideValidator (component)          │   │
│  └─┬──────────────┬──────────────┬────────┘   │
│    │              │              │             │
│    ▼              ▼              ▼             │
│  ┌─────────────────────────────────────────┐ │
│  │  Abstractions (DIP, OCP, ISP):          │ │
│  │  • PaymentRepository (any database)     │ │
│  │  • StripeSessionFetcher (any provider) │ │
│  │  • RideValidator (focused validation)  │ │
│  │  • RideBookingServiceClient (Feign)    │ │
│  └─────────────────────────────────────────┘ │
│    │              │              │             │
│    ▼              ▼              ▼             │
│  ┌─────────────────────────────────────────┐ │
│  │  Concrete Implementations (Low-level):   │ │
│  │  • Spring Data JPA (MySQL)               │ │
│  │  • StripeSessionFetcherImpl (Stripe)     │ │
│  │  • Feign Proxy (HTTP to Ride Service)   │ │
│  └─────────────────────────────────────────┘ │
│                                                 │
└─────────────────────────────────────────────────┘
```

---

## Conclusion

The Payment Service module exemplifies **professional SOLID design**:

1. **Single Responsibility**: Each class has one reason to change
2. **Open/Closed**: Extensible via interfaces, closed for modification
3. **Liskov Substitution**: Implementations are properly substitutable
4. **Interface Segregation**: Clients depend only on needed methods
5. **Dependency Inversion**: High-level modules depend on abstractions

This architecture enables:
- ✅ Easy unit testing with mocks
- ✅ Support for multiple payment providers
- ✅ Low coupling between modules
- ✅ High code reusability
- ✅ Easy maintenance and future enhancements

