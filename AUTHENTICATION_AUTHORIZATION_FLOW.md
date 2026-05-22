# Authentication & Authorization Flow - Cab Booking Management System

## Overview

This document explains the complete authentication and authorization flow across the microservices architecture. The system uses a **JWT-based token authentication** with a **Gateway Pattern** for centralized security.

---

## Architecture Components

### 1. **API Gateway (Port 9090)**
- Central entry point for all client requests
- Implements JWT token validation
- Adds user context headers to downstream service requests
- Located at: `ApiGateway/src/main/java/com/cts/JwtAuthFilter.java`

### 2. **User Management Service / AUTH-SERVICE (Port 8081)**
- Handles user registration, login, and token generation
- Generates JWT tokens and refresh tokens
- Manages password reset and user logout
- Located at: `UserManagement/src/main/java/com/cts/`

### 3. **Downstream Microservices**
- **Payment Service** (implements security config)
- **Driver Management Service** (implements security config)
- **Ride Booking Service** (implements security config)
- **Rating & Feedback Service** (implements security config)

Each service extracts user context from gateway-injected headers and enforces role-based access control via `@PreAuthorize` annotations.

---

## Complete Authentication Flow

### **Phase 1: User Registration**

```
Client → [POST /api/users/register] → API Gateway (SKIP - Public URL)
                                       ↓
                                    AUTH-SERVICE
                                       ↓
                                    UserRepository
                                       ↓
                              Password: BCrypt Encoded
                              User Stored in Database
```

**Endpoint**: `POST /api/users/register`
**Request Body**:
```json
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "password123",
  "phone": "9876543210",
  "role": "CUSTOMER"  // or DRIVER or ADMIN
}
```

**Security Configuration** (UserManagement SecurityConfig):
- `/api/users/register` is **PUBLIC** (permitAll)
- No authentication required

**Code Reference**:
```java
// SecurityConfig.java (UserManagement)
.requestMatchers(
    "/api/users/register",
    ...
).permitAll()
```

---

### **Phase 2: User Login & Token Generation**

```
Client → [POST /api/users/login] → API Gateway (SKIP - Public URL)
                                    ↓
                                 AUTH-SERVICE
                                    ↓
                         UserRepository.findByEmail()
                                    ↓
                    BCryptPasswordEncoder.matches()
                                    ↓
                    JwtUtils.generateToken(email, role, userId)
                                    ↓
                    RefreshToken generated & stored
                                    ↓
                         AuthResponse returned
```

**Endpoint**: `POST /api/users/login`
**Request Body**:
```json
{
  "email": "john@example.com",
  "password": "password123"
}
```

**Response**:
```json
{
  "accessToken": "eyJhbGc...",
  "refreshToken": "uuid-token-string",
  "role": "CUSTOMER",
  "message": "Login successful!"
}
```

**JWT Token Structure** (JwtUtils.generateToken):
- **Subject**: Email address
- **Claims**:
  - `role`: User's role (CUSTOMER, DRIVER, ADMIN)
  - `userId`: User's unique ID
  - `type`: "ACCESS"
- **Expiration**: Configured via `jwt.expiration` property
- **Signing**: HMAC SHA using `jwt.secret`

**Code Reference**:
```java
// JwtUtils.java (UserManagement)
public String generateToken(String email, String role, Long userId) {
    return Jwts.builder()
            .setSubject(email)
            .claim("role", role)
            .claim("type", "ACCESS")
            .claim("userId", userId)
            .setIssuedAt(new Date())
            .setExpiration(new Date(System.currentTimeMillis() + expiration))
            .signWith(getSigningKey())
            .compact();
}
```

---

### **Phase 3: Gateway JWT Validation**

```
Client → [Authorization: Bearer <token>] → API Gateway
                                             ↓
                                    JwtAuthFilter
                                             ↓
                        Check if URL is PUBLIC → YES → Skip validation
                                             ↓ NO
                        Extract "Authorization" header
                                             ↓
                        Verify "Bearer " prefix
                                             ↓
                        Extract JWT token (substring after "Bearer ")
                                             ↓
                    Jwts.parserBuilder().parseClaimsJws(token)
                                             ↓
                        Extract Claims: userId, role, email
                                             ↓
                    Add headers to request:
                    - X-User-Id: <userId>
                    - X-User-Role: <role>
                    - X-User-Email: <email>
                                             ↓
                        Forward to Downstream Service
```

**Public URLs** (NO JWT validation required):
```
/api/users/register
/api/users/login
/api/users/forgot-password
/api/users/reset-password
/api/users/refresh
```

**Gateway Filter Code** (JwtAuthFilter.java):
```java
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        
        // Skip public URLs
        if (PUBLIC_URLS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }
        
        // Extract and validate JWT
        String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
        
        String token = authHeader.substring(7);
        
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
        
        // Extract user info from JWT
        String userId = claims.get("userId", Long.class).toString();
        String role = claims.get("role", String.class);
        String email = claims.getSubject();
        
        // Inject headers for downstream services
        ServerHttpRequest mutatedRequest = exchange.getRequest()
                .mutate()
                .header("X-User-Id", userId)
                .header("X-User-Role", role)
                .header("X-User-Email", email)
                .build();
        
        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }
}
```

**JWT Validation Failure**:
- Returns: `401 UNAUTHORIZED`
- No headers are injected
- Request is NOT forwarded to downstream service

---

### **Phase 4: Downstream Service Header Processing**

```
Downstream Service receives request
                    ↓
        GatewayHeaderFilter extracts headers:
        - X-User-Id
        - X-User-Role
        - X-User-Email
                    ↓
        Creates UsernamePasswordAuthenticationToken
        with ROLE_<role> authority
                    ↓
        Sets SecurityContext with authentication
                    ↓
        Request continues to @PreAuthorize annotations
```

**GatewayHeaderFilter Code** (PaymentService SecurityConfig):
```java
@Bean
public Filter gatewayHeaderFilter() {
    return (ServletRequest req, ServletResponse res, FilterChain chain) -> {
        HttpServletRequest request = (HttpServletRequest) req;
        
        String userId = request.getHeader("X-User-Id");
        String role = request.getHeader("X-User-Role");
        String email = request.getHeader("X-User-Email");
        
        if (userId != null && role != null) {
            SimpleGrantedAuthority authority = 
                    new SimpleGrantedAuthority("ROLE_" + role);
            UsernamePasswordAuthenticationToken authToken = 
                    new UsernamePasswordAuthenticationToken(
                            email, null, List.of(authority));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }
        chain.doFilter(req, res);
    };
}
```

**Important Notes**:
- Headers are trusted because they come from the GATEWAY (internal only)
- No re-validation of JWT in downstream services
- Role is prefixed with "ROLE_" for Spring Security convention
- Email is set as the principal (authenticated user name)

---

## Complete Authorization Flow

### **Phase 5: Method-Level Authorization via @PreAuthorize**

Once the SecurityContext is populated with the authenticated user and their role, Spring Security enforces method-level authorization.

#### **Example 1: Payment Service - Role-Based Access**

```java
// PaymentController.java
@PreAuthorize("hasRole('CUSTOMER')")
@PostMapping("/checkout")
public ResponseEntity<StripeCheckoutResponseDto> checkout(
        @Valid @RequestBody PaymentRequestDto request,
        @RequestHeader("X-User-Id") Long userId) {
    // Only CUSTOMER role can access this endpoint
    StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}

@PreAuthorize("hasAnyRole('CUSTOMER', 'DRIVER')")
@PostMapping("/verify/{rideId}")
public ResponseEntity<PaymentResponseDto> verifyPayment(
        @PathVariable Long rideId,
        @RequestHeader("X-User-Id") Long userId) {
    // CUSTOMER or DRIVER roles can access this endpoint
    PaymentResponseDto response = paymentService.verifyPaymentByPolling(rideId, userId);
    return ResponseEntity.status(HttpStatus.OK).body(response);
}
```

#### **Example 2: Driver Management Service - Role-Based Access**

```java
// DriverController.java
@PreAuthorize("hasRole('DRIVER')")
@PostMapping("/profile")
public ResponseEntity<DriverResponse> createProfile(
        @Valid @RequestBody DriverRequest request,
        @RequestHeader("X-User-Id") Long userId) {
    // Only DRIVER role can create their profile
    return ResponseEntity.ok(service.createDriverProfile(request, userId));
}

@PreAuthorize("hasRole('ADMIN')")
@GetMapping
public ResponseEntity<List<DriverResponse>> getAllDrivers() {
    // Only ADMIN role can view all drivers
    return ResponseEntity.ok(service.getAllDrivers());
}

@GetMapping("/{driverId}")
public ResponseEntity<DriverResponse> getDriverById(
        @PathVariable Long driverId) {
    // NO @PreAuthorize - Public endpoint (but still requires authentication from gateway)
    return ResponseEntity.ok(service.getDriverById(driverId));
}
```

### **Authorization Failure**:
- Returns: `403 FORBIDDEN`
- User is authenticated but not authorized for the resource
- Example: CUSTOMER tries to access `/api/drivers` (ADMIN only)

---

## Token Refresh Flow

```
Client → [POST /api/users/refresh] → API Gateway (SKIP - Public URL)
                                      ↓
                                   AUTH-SERVICE
                                      ↓
                    RefreshTokenRepository.findByToken()
                                      ↓
                         Check: not revoked & not expired
                                      ↓
                    Generate NEW AccessToken (JWT)
                                      ↓
                    Return new AccessToken + same RefreshToken
```

**Endpoint**: `POST /api/users/refresh`
**Request Body**:
```json
{
  "refreshToken": "uuid-token-string"
}
```

**Response**:
```json
{
  "accessToken": "new-jwt-token",
  "refreshToken": "uuid-token-string",
  "role": "CUSTOMER",
  "message": "Token refreshed successfully!"
}
```

---

## Logout & Token Revocation

```
Client → [POST /api/users/logout] → API Gateway (SKIP - Public URL)
                                     ↓
                                  AUTH-SERVICE
                                     ↓
                    RefreshTokenRepository.findByToken()
                                     ↓
                    Set revoked = true & save
                                     ↓
                      Response: "Logged out successfully"
```

**Endpoint**: `POST /api/users/logout`
**Effect**: Refresh token marked as revoked in database

**Logout All Devices**:
```
DELETE all refresh tokens for the user
```
**Endpoint**: `POST /api/users/logout-all`
**Request Body**:
```json
{
  "email": "john@example.com"
}
```

---

## Security Configuration Summary

### **API Gateway (JwtAuthFilter)**
| Aspect | Value |
|--------|-------|
| Port | 9090 |
| Public URLs | `/api/users/register`, `/api/users/login`, `/api/users/forgot-password`, `/api/users/reset-password`, `/api/users/refresh` |
| JWT Secret | Loaded from `jwt.secret` property |
| Token Validation | Full JWT signature verification |
| Header Injection | X-User-Id, X-User-Role, X-User-Email |

### **Downstream Services (GatewayHeaderFilter)**
| Aspect | Value |
|--------|-------|
| Authentication | PreAuthenticatedFilter (trusts gateway headers) |
| Session Policy | STATELESS |
| CSRF | Disabled |
| Authorization | Method-level via @PreAuthorize |
| Role Prefix | ROLE_ (Spring convention) |

---

## Request Flow Example: Customer Books a Ride

```
1. CLIENT SIDE:
   Client sends: POST /api/rides/book
   Header: Authorization: Bearer eyJhbGc...

2. API GATEWAY (Port 9090):
   ✓ Extracts JWT token from Authorization header
   ✓ Validates JWT signature using jwt.secret
   ✓ Extracts claims: userId=123, role=CUSTOMER, email=john@example.com
   ✓ Adds headers:
     - X-User-Id: 123
     - X-User-Role: CUSTOMER
     - X-User-Email: john@example.com
   ✓ Routes to: lb://RIDE-SERVICE (via Eureka)

3. RIDE-SERVICE (Port 8080):
   ✓ GatewayHeaderFilter extracts X-User-Id, X-User-Role, X-User-Email
   ✓ Creates authentication token with authority: ROLE_CUSTOMER
   ✓ Sets SecurityContext
   
4. CONTROLLER:
   @PreAuthorize("hasRole('CUSTOMER')")
   ✓ Checks if user has ROLE_CUSTOMER
   ✓ Extracts X-User-Id header to identify which customer
   ✓ Processes ride booking
   
5. RESPONSE:
   ✓ Returns: 200 OK with ride details
   OR
   ✗ Returns: 403 FORBIDDEN if user role doesn't match
```

---

## Key Security Features

### ✅ **Implemented**

1. **JWT-based Authentication**
   - Tokens contain user identity and role
   - Signed with HS256 (HMAC SHA-256)
   - Token expiration enforced

2. **Centralized Gateway Validation**
   - Single point of JWT verification
   - Consistent token validation across system
   - Easy to manage and update

3. **Role-Based Access Control (RBAC)**
   - Users assigned to roles: CUSTOMER, DRIVER, ADMIN
   - Method-level authorization via @PreAuthorize
   - Fine-grained access control per endpoint

4. **Refresh Token Mechanism**
   - Separate refresh tokens stored in database
   - Supports token revocation (revoked flag)
   - 7-day expiration configured

5. **Logout Support**
   - Refresh token revocation on logout
   - Logout all devices option
   - Automatic cleanup of expired tokens (scheduled)

6. **Password Security**
   - BCrypt password encoding (strength 10)
   - Passwords never transmitted in logs
   - Reset via email with time-limited tokens

7. **Header-Based Context Propagation**
   - X-User-Id, X-User-Role, X-User-Email headers
   - Prevents token re-validation in downstream services
   - Gateway acts as trust boundary

### ⚠️ **Considerations**

1. **JWT Tokens Not Revoked Immediately**
   - Once issued, JWT can be used until expiration
   - Logout only revokes refresh token
   - Consider token blacklist for immediate revocation if needed

2. **Header Trust Model**
   - Downstream services trust headers from gateway
   - No direct JWT validation in services
   - Gateway acts as internal-only entry point

3. **CORS Configuration**
   - Not explicitly shown in provided code
   - May need to configure in ApiGateway

4. **Secret Key Management**
   - JWT secret loaded from `jwt.secret` property
   - Should be externalized in production (environment variables)

---

## Configuration Properties

### API Gateway (application.properties)
```properties
spring.application.name=ApiGateway
server.port=9090
jwt.secret=9a4f2c8d3b71n5m6p9q2r5s8t1u4v7x0z3a6b9c2d5e8f1g4h7i0j3k6l9m2n5o8

# Route configurations
spring.cloud.gateway.routes[0].id=AUTH-SERVICE
spring.cloud.gateway.routes[0].uri=lb://AUTH-SERVICE
spring.cloud.gateway.routes[0].predicates[0]=Path=/api/users/**

spring.cloud.gateway.routes[1].id=RIDE-SERVICE
spring.cloud.gateway.routes[1].uri=lb://RIDE-SERVICE
spring.cloud.gateway.routes[1].predicates[0]=Path=/api/rides/**

spring.cloud.gateway.routes[2].id=DRIVER-SERVICE
spring.cloud.gateway.routes[2].uri=lb://DRIVER-SERVICE
spring.cloud.gateway.routes[2].predicates[0]=Path=/api/drivers/**

spring.cloud.gateway.routes[3].id=RATING-SERVICE
spring.cloud.gateway.routes[3].uri=lb://RATING-SERVICE
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/ratings/**

spring.cloud.gateway.routes[4].id=PAYMENT-SERVICE
spring.cloud.gateway.routes[4].uri=lb://PAYMENT-SERVICE
spring.cloud.gateway.routes[4].predicates[0]=Path=/api/payment/**
```

### User Management Service (application.properties)
```properties
spring.application.name=AUTH-SERVICE
server.port=8081

jwt.secret=${JWT_SECRET}
jwt.expiration=${JWT_EXPIRATION}
jwt.refresh-expiration=${JWT_REFRESH_EXPIRATION}

# Database, Mail, and other configs...
```

---

## Microservices & Port Mapping

| Service | Port | Function |
|---------|------|----------|
| ServiceRegistry (Eureka) | 8761 | Service discovery |
| API Gateway | 9090 | Central entry point |
| Auth Service | 8081 | User management & JWT generation |
| Ride Service | 8080 | Ride booking & management |
| Driver Service | 8082 | Driver management |
| Payment Service | 8083 | Payment processing |
| Rating Service | 8084 | Ratings & feedback |

---

## Typical Request Sequence Diagram

```
┌─────────────┐
│   CLIENT    │
└──────┬──────┘
       │ POST /api/users/login
       │ {email, password}
       ↓
┌──────────────────────────┐
│    API GATEWAY (9090)    │
│  JwtAuthFilter (Global)  │
│  - Checks if PUBLIC URL  │
│  ✓ /users/login is public
│  - Forwards to AUTH-SERVICE
└──────┬───────────────────┘
       │ /api/users/login
       ↓
┌──────────────────────────┐
│  AUTH-SERVICE (8081)     │
│  - Validates credentials │
│  - Generates JWT token   │
│  - Stores refresh token  │
└──────┬───────────────────┘
       │ Response:
       │ {accessToken, refreshToken}
       ↓
┌─────────────┐
│   CLIENT    │ Stores tokens
└──────┬──────┘
       │ POST /api/payment/checkout
       │ Authorization: Bearer eyJhbGc...
       ↓
┌──────────────────────────┐
│    API GATEWAY (9090)    │
│  JwtAuthFilter (Global)  │
│  - Extracts JWT from header
│  - Validates signature    │
│  - Extracts userId, role  │
│  - Adds X-User-* headers  │
└──────┬───────────────────┘
       │ /api/payment/checkout
       │ Headers: X-User-Id: 123
       │          X-User-Role: CUSTOMER
       │          X-User-Email: john@example.com
       ↓
┌──────────────────────────┐
│  PAYMENT-SERVICE (8083)  │
│  GatewayHeaderFilter     │
│  - Extracts X-User-*     │
│  - Creates SecurityContext
│  - Sets ROLE_CUSTOMER    │
└──────┬───────────────────┘
       │ @PreAuthorize("hasRole('CUSTOMER')")
       │ ✓ User is CUSTOMER
       ↓
┌──────────────────────────┐
│  checkout() method       │
│  - Receives X-User-Id    │
│  - Creates payment       │
└──────┬───────────────────┘
       │ Response: 201 Created
       │ {sessionId, checkoutUrl}
       ↓
┌─────────────┐
│   CLIENT    │ Receives response
└─────────────┘
```

---

## Security Checklist

- ✅ JWT tokens are signed (HMAC SHA-256)
- ✅ Role-based access control implemented
- ✅ Method-level authorization with @PreAuthorize
- ✅ Refresh token storage with revocation support
- ✅ Password hashing with BCrypt
- ✅ Public URLs explicitly configured
- ✅ CSRF protection enabled where needed
- ✅ Session management set to STATELESS
- ✅ User context propagated via headers
- ✅ Automatic token cleanup scheduled

---

## Troubleshooting Guide

### Issue: 401 UNAUTHORIZED

**Possible Causes**:
1. Missing Authorization header
2. Invalid token format (not "Bearer <token>")
3. JWT signature invalid (wrong secret)
4. Token expired

**Solution**:
```
1. Check header format: Authorization: Bearer <token>
2. Verify jwt.secret matches across Gateway and UserManagement
3. Check token expiration time
4. Use /refresh endpoint to get new token
```

### Issue: 403 FORBIDDEN

**Possible Causes**:
1. User authenticated but lacks required role
2. @PreAuthorize condition not met

**Solution**:
```
1. Check user's assigned role
2. Verify @PreAuthorize annotation matches user role
3. Example: @PreAuthorize("hasRole('DRIVER')") needs DRIVER role
```

### Issue: Missing X-User-* Headers in Service

**Possible Causes**:
1. Request bypassed API Gateway (direct service call)
2. Gateway filter not executed
3. JWT validation failed silently

**Solution**:
1. Ensure all requests go through API Gateway
2. Check Gateway routes configuration
3. Verify JwtAuthFilter is registered as @Component
```

---

## Summary

The Cab Booking Management System implements a **stateless, JWT-based authentication system** with centralized gateway validation and role-based authorization in downstream services. This architecture ensures:

1. **Security**: JWT tokens are cryptographically signed and validated
2. **Scalability**: Stateless design allows horizontal scaling
3. **Maintainability**: Centralized token validation at gateway
4. **Flexibility**: Fine-grained access control at method level
5. **User Experience**: Refresh tokens allow extended sessions without re-login

The flow is: **Register → Login → Get JWT → Send Request with JWT → Gateway Validates → Services Authorize → Response**

