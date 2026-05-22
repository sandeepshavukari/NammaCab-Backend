# Cab Booking Management System - Complete API Documentation

**For Frontend Developers** | No Backend Exploration Needed

---

## 📋 Table of Contents

1. [System Overview](#system-overview)
2. [Architecture & Access Points](#architecture--access-points)
3. [Authentication & Authorization](#authentication--authorization)
4. [API Gateway Routes](#api-gateway-routes)
5. [User Management API](#user-management-api)
6. [Ride Booking API](#ride-booking-api)
7. [Driver Management API](#driver-management-api)
8. [Payment Service API](#payment-service-api)
9. [Rating & Feedback API](#rating--feedback-api)
10. [Data Models & Enums](#data-models--enums)
11. [Error Handling](#error-handling)
12. [Frontend Implementation Guide](#frontend-implementation-guide)
13. [Complete User Journeys](#complete-user-journeys)
14. [Postman Collection Examples](#postman-collection-examples)

---

## System Overview

The **Cab Booking Management System** is a microservices-based ride-hailing platform where:

- **Customers** can book rides, pay via Stripe, and rate drivers
- **Drivers** can accept rides, update their status, and provide service
- **Admins** can manage drivers and rides
- **All requests** go through a single **API Gateway** for JWT validation
- **Backend complexity** is hidden - frontend only needs to know the public API URLs

### Key Features
✅ JWT-based Authentication  
✅ Role-based Access Control (CUSTOMER, DRIVER, ADMIN)  
✅ Stripe Integrated Payments  
✅ Real-time Ride Tracking  
✅ Driver Ratings & Feedback  
✅ Password Reset via Email  
✅ Token Refresh Mechanism  

---

## Architecture & Access Points

### Deployment Topology

```
┌─────────────┐
│   CLIENTS   │ (Web Browser / Mobile App)
└──────┬──────┘
       │ All requests through:
       ▼
┌─────────────────────────────────────┐
│  API GATEWAY (Single Entry Point)   │
│  http://localhost:9090              │
│  - Validates JWT tokens             │
│  - Routes to appropriate service    │
│  - Injects user context headers     │
└──────┬──────────────────────────────┘
       │
       ├─────────────────┬────────────────┬──────────────┬──────────────┐
       ▼                 ▼                ▼              ▼              ▼
  ┌─────────────┐ ┌──────────────┐ ┌───────────┐ ┌──────────────┐ ┌──────────┐
  │  Auth Svc   │ │  Ride Svc    │ │ Driver    │ │  Payment     │ │ Rating   │
  │ :8081       │ │  :8083       │ │ Svc :8082 │ │  Svc :8084   │ │ :8085    │
  └─────────────┘ └──────────────┘ └───────────┘ └──────────────┘ └──────────┘
```

### ✅ Frontend Only Uses the Gateway

**DO NOT** call services directly (e.g., `localhost:8081`, `localhost:8082`). Always route through:

```
http://localhost:9090/api/{service}/{endpoint}
```

---

## Authentication & Authorization

### 🔐 How Security Works

1. **User logs in** → Gets JWT access token + refresh token
2. **Every request** includes `Authorization: Bearer <token>` header
3. **Gateway validates** the JWT and extracts user info
4. **Gateway injects** user headers (`X-User-Id`, `X-User-Role`, `X-User-Email`)
5. **Backend services** trust these headers for authorization

### Authorization Header Format

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWI...
```

### Token Structure (JWT Claims)

```json
{
  "sub": "user@example.com",        // Email (subject)
  "userId": 123,                     // User ID
  "role": "CUSTOMER",                // Role: CUSTOMER, DRIVER, or ADMIN
  "type": "ACCESS",                  // Token type
  "iat": 1713168000,                 // Issued at (unix timestamp)
  "exp": 1713254400                  // Expires at (unix timestamp)
}
```

### Token Expiration

- **Access Token**: Short-lived (typically 24 hours)
- **Refresh Token**: Long-lived (7 days)

When access token expires → use refresh token to get a new one.

### User Roles & Permissions

| Feature | CUSTOMER | DRIVER | ADMIN |
|---------|----------|--------|-------|
| Registration | ✅ | ✅ | ✅ |
| Login | ✅ | ✅ | ✅ |
| Book Ride | ✅ | ❌ | ❌ |
| Cancel Ride | ✅ | ❌ | ❌ |
| View My Rides | ✅ | ✅ | ❌ |
| Accept Ride | ❌ | ✅ | ❌ |
| Update Ride Status | ❌ | ✅ | ❌ |
| Create Driver Profile | ❌ | ✅ | ❌ |
| Update Driver Status | ❌ | ✅ | ❌ |
| View All Drivers | ❌ | ❌ | ✅ |
| Assign Driver | ❌ | ❌ | ✅ |
| Make Payment | ✅ | ❌ | ❌ |
| Rate Driver | ✅ | ❌ | ❌ |

---

## API Gateway Routes

The API Gateway (port 9090) routes requests based on URL paths:

| Path | Routes To | Service | Port |
|------|-----------|---------|------|
| `/api/users/**` | User Management | AUTH-SERVICE | 8081 |
| `/api/rides/**` | Ride Booking | RIDE-SERVICE | 8083 |
| `/api/drivers/**` | Driver Management | DRIVER-SERVICE | 8082 |
| `/api/ratings/**` | Rating & Feedback | RATING-SERVICE | 8085 |
| `/api/payment/**` | Payment Processing | PAYMENT-SERVICE | 8084 |
| `/public/**` | Payment Service (Stripe redirects) | PAYMENT-SERVICE | 8084 |

### Public Endpoints (No JWT Required)

These endpoints do NOT require an Authorization header:

```
POST /api/users/register
POST /api/users/login
POST /api/users/forgot-password
POST /api/users/reset-password
POST /api/users/refresh
```

### Protected Endpoints

All other endpoints require:
- Valid JWT token in `Authorization: Bearer <token>` header
- User with appropriate role for the operation

---

## User Management API

**Service**: AUTH-SERVICE (via Gateway)  
**Base URL**: `http://localhost:9090/api/users`

### 1. Register User

```http
POST /api/users/register
Content-Type: application/json
```

**Request Body**:
```json
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "Pass@12345",
  "phone": "9876543210",
  "role": "CUSTOMER"
}
```

**Response** (200 OK):
```json
"User registered successfully!"
```

**Validation Rules**:
- Name: 2-50 characters
- Email: Valid email format
- Password: Min 8 chars, must contain uppercase, number, special char (@#$%^&+=!)
- Phone: Exactly 10 digits
- Role: CUSTOMER, DRIVER, or ADMIN

**Error Responses**:
- `400 Bad Request`: Email already exists or validation error
- `400 Bad Request`: Invalid password format

---

### 2. Login

```http
POST /api/users/login
Content-Type: application/json
```

**Request Body**:
```json
{
  "email": "john@example.com",
  "password": "Pass@12345"
}
```

**Response** (200 OK):
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000",
  "role": "CUSTOMER",
  "message": "Login successful!"
}
```

**Error Responses**:
- `404 Not Found`: User not found
- `401 Unauthorized`: Invalid credentials (wrong password)

**Frontend Usage**:
```javascript
// Store both tokens
localStorage.setItem('accessToken', response.token);
localStorage.setItem('refreshToken', response.refreshToken);
// Add to all subsequent requests
headers: { 'Authorization': `Bearer ${response.token}` }
```

---

### 3. Get Current User Profile

```http
GET /api/users/profile
Authorization: Bearer <accessToken>
X-User-Email: john@example.com
```

**Response** (200 OK):
```json
{
  "userId": 1,
  "name": "John Doe",
  "email": "john@example.com",
  "phone": "9876543210",
  "role": "CUSTOMER"
}
```

---

### 4. Forgot Password

```http
POST /api/users/forgot-password
Content-Type: application/json
```

**Request Body**:
```json
{
  "email": "john@example.com"
}
```

**Response** (200 OK):
```json
"Password reset link sent to your email!"
```

**How it works**:
1. Generates a reset token
2. Sends email with link containing the token
3. User clicks link and is redirected to frontend password reset page
4. Frontend extracts token from URL and calls `/reset-password`

---

### 5. Reset Password

```http
POST /api/users/reset-password
Content-Type: application/json
```

**Request Body**:
```json
{
  "token": "550e8400-e29b-41d4-a716-446655440000",
  "newPassword": "NewPass@12345"
}
```

**Response** (200 OK):
```json
"Password reset successfully!"
```

**Error Responses**:
- `400 Bad Request`: Invalid or expired token
- `400 Bad Request`: Invalid password format

---

### 6. Refresh Access Token

```http
POST /api/users/refresh
Content-Type: application/json
```

**Request Body**:
```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response** (200 OK):
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000",
  "role": "CUSTOMER",
  "message": "Token refreshed successfully!"
}
```

**Frontend Usage**:
```javascript
// When access token expires, call this automatically
const response = await fetch('/api/users/refresh', {
  method: 'POST',
  body: JSON.stringify({
    refreshToken: localStorage.getItem('refreshToken')
  })
});
// Update stored token
localStorage.setItem('accessToken', response.token);
```

---

### 7. Logout (Single Device)

```http
POST /api/users/logout
Authorization: Bearer <accessToken>
Content-Type: application/json
```

**Request Body**:
```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response** (200 OK):
```json
"Logged out successfully!"
```

---

### 8. Logout All Devices

```http
POST /api/users/logout-all
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
"Logged out from all devices!"
```

---

## Ride Booking API

**Service**: RIDE-SERVICE (via Gateway)  
**Base URL**: `http://localhost:9090/api/rides`  
**Auth Required**: Yes (except noted endpoints)

### 1. Book a Ride

```http
POST /api/rides/book
Authorization: Bearer <accessToken>
X-User-Id: 1
Content-Type: application/json
```

**Request Body**:
```json
{
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai"
}
```

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "driverId": null,
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai",
  "fare": 254.00,
  "status": "REQUESTED",
  "createdAt": "2024-04-15T10:30:00",
  "updatedAt": "2024-04-15T10:30:00"
}
```

**Role Required**: CUSTOMER  
**Status After Booking**: REQUESTED (waiting for driver)

---

### 2. Get Available Rides (Driver)

```http
GET /api/rides/available
Authorization: Bearer <accessToken>
X-User-Id: 2
```

**Response** (200 OK):
```json
[
  {
    "rideId": 1,
    "userId": 1,
    "pickupLocation": "MG Road, Chennai",
    "dropoffLocation": "T Nagar, Chennai",
    "fare": 254.00,
    "status": "REQUESTED",
    "createdAt": "2024-04-15T10:30:00",
    "updatedAt": "2024-04-15T10:30:00"
  },
  {
    "rideId": 2,
    "userId": 3,
    "pickupLocation": "Guindy, Chennai",
    "dropoffLocation": "Anna Nagar, Chennai",
    "fare": 186.00,
    "status": "REQUESTED",
    "createdAt": "2024-04-15T10:35:00",
    "updatedAt": "2024-04-15T10:35:00"
  }
]
```

**Role Required**: DRIVER

---

### 3. Accept a Ride (Driver)

```http
PUT /api/rides/accept/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 2
Content-Type: application/json
```

**Request Body**: Empty

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "driverId": 2,
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai",
  "fare": 254.00,
  "status": "ACCEPTED",
  "createdAt": "2024-04-15T10:30:00",
  "updatedAt": "2024-04-15T10:35:00"
}
```

**Role Required**: DRIVER  
**Status Change**: REQUESTED → ACCEPTED

---

### 4. Update Ride Status (Driver)

```http
PUT /api/rides/status/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 2
Content-Type: application/json
```

**Request Body**:
```json
{
  "status": "IN_PROGRESS"
}
```

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "driverId": 2,
  "status": "IN_PROGRESS",
  "fare": 254.00,
  "updatedAt": "2024-04-15T10:40:00"
}
```

**Valid Status Transitions**:
- ACCEPTED → IN_PROGRESS
- IN_PROGRESS → COMPLETED

**Role Required**: DRIVER

---

### 5. Cancel Ride (Customer)

```http
PUT /api/rides/cancel/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 1
Content-Type: application/json
```

**Request Body**: Empty

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "status": "CANCELLED",
  "fare": 254.00
}
```

**Can Only Cancel**: REQUESTED or ACCEPTED stages  
**Cannot Cancel**: If ride already COMPLETED or CANCELLED  
**Role Required**: CUSTOMER

---

### 6. Get My Rides (Customer)

```http
GET /api/rides/my-rides
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (200 OK):
```json
[
  {
    "rideId": 1,
    "userId": 1,
    "driverId": 2,
    "pickupLocation": "MG Road, Chennai",
    "dropoffLocation": "T Nagar, Chennai",
    "fare": 254.00,
    "status": "COMPLETED",
    "createdAt": "2024-04-15T10:30:00",
    "updatedAt": "2024-04-15T10:50:00"
  }
]
```

**Role Required**: CUSTOMER

---

### 7. Get My Rides (Driver)

```http
GET /api/rides/my-rides/driver
Authorization: Bearer <accessToken>
X-User-Id: 2
```

**Response** (200 OK):
```json
[
  {
    "rideId": 1,
    "userId": 1,
    "driverId": 2,
    "pickupLocation": "MG Road, Chennai",
    "dropoffLocation": "T Nagar, Chennai",
    "fare": 254.00,
    "status": "COMPLETED",
    "createdAt": "2024-04-15T10:30:00",
    "updatedAt": "2024-04-15T10:50:00"
  }
]
```

**Role Required**: DRIVER

---

### 8. Get Ride by ID

```http
GET /api/rides/{rideId}
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "driverId": 2,
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai",
  "fare": 254.00,
  "status": "COMPLETED",
  "createdAt": "2024-04-15T10:30:00",
  "updatedAt": "2024-04-15T10:50:00"
}
```

---

### 9. Assign Driver (Admin)

```http
PUT /api/rides/assign/{rideId}
Authorization: Bearer <accessToken>
Content-Type: application/json
```

**Request Body**:
```json
{
  "driverId": 2
}
```

**Response** (200 OK):
```json
{
  "rideId": 1,
  "userId": 1,
  "driverId": 2,
  "status": "ACCEPTED",
  "fare": 254.00
}
```

**Role Required**: ADMIN

---

### Ride Status State Machine

```
REQUESTED
    ↓ (Driver accepts or Admin assigns)
ACCEPTED
    ↓ (Driver starts trip)
IN_PROGRESS
    ↓ (Driver completes trip)
COMPLETED
    → (Customer can now pay and rate)

OR

REQUESTED → CANCELLED (by customer before accepting)
ACCEPTED → CANCELLED (by customer before driver starts)
```

---

## Driver Management API

**Service**: DRIVER-SERVICE (via Gateway)  
**Base URL**: `http://localhost:9090/api/drivers`  
**Auth Required**: Yes

### 1. Create Driver Profile

```http
POST /api/drivers/profile
Authorization: Bearer <accessToken>
X-User-Id: 2
Content-Type: application/json
```

**Request Body**:
```json
{
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  }
}
```

**Response** (200 OK):
```json
{
  "driverId": 1,
  "authUserId": 2,
  "name": "Ravi Kumar",
  "email": "ravi@example.com",
  "phone": "9876543210",
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  },
  "status": "OFFLINE"
}
```

**Validation**:
- License Number Format: `XX01 2024 1234` (2 letters + numbers)
- Vehicle Number Format: `TN01AB1234` (2 letters + 2 digits + 2 letters + 4 digits)
- Can only create one profile per driver user

**Role Required**: DRIVER

---

### 2. Get My Driver Profile

```http
GET /api/drivers/profile
Authorization: Bearer <accessToken>
X-User-Id: 2
```

**Response** (200 OK):
```json
{
  "driverId": 1,
  "authUserId": 2,
  "name": "Ravi Kumar",
  "email": "ravi@example.com",
  "phone": "9876543210",
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  },
  "status": "AVAILABLE"
}
```

**Role Required**: DRIVER

---

### 3. Update Driver Status

```http
PUT /api/drivers/status?status=AVAILABLE
Authorization: Bearer <accessToken>
X-User-Id: 2
```

**Query Parameter**: `status` (AVAILABLE | BUSY | OFFLINE)

**Response** (200 OK):
```json
{
  "driverId": 1,
  "authUserId": 2,
  "name": "Ravi Kumar",
  "status": "AVAILABLE"
}
```

**Status Meanings**:
- **AVAILABLE**: Driver is ready to accept rides
- **BUSY**: Driver is currently on a ride
- **OFFLINE**: Driver is not available

**Role Required**: DRIVER

---

### 4. Get Driver by ID

```http
GET /api/drivers/{driverId}
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
{
  "driverId": 1,
  "authUserId": 2,
  "name": "Ravi Kumar",
  "email": "ravi@example.com",
  "phone": "9876543210",
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  },
  "status": "AVAILABLE"
}
```

---

### 5. Get Available Drivers

```http
GET /api/drivers/available
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
[
  {
    "driverId": 1,
    "name": "Ravi Kumar",
    "email": "ravi@example.com",
    "status": "AVAILABLE"
  },
  {
    "driverId": 2,
    "name": "Kumar Raj",
    "email": "kumraj@example.com",
    "status": "AVAILABLE"
  }
]
```

---

### 6. Get All Drivers (Admin Only)

```http
GET /api/drivers
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
[
  {
    "driverId": 1,
    "name": "Ravi Kumar",
    "email": "ravi@example.com",
    "status": "AVAILABLE"
  },
  {
    "driverId": 2,
    "name": "Kumar Raj",
    "email": "kumraj@example.com",
    "status": "BUSY"
  }
]
```

**Role Required**: ADMIN

---

## Payment Service API

**Service**: PAYMENT-SERVICE (via Gateway)  
**Base URL**: `http://localhost:9090/api/payment`  
**Auth Required**: Yes

### 1. Create Checkout Session (Stripe)

```http
POST /api/payment/checkout
Authorization: Bearer <accessToken>
X-User-Id: 1
Content-Type: application/json
```

**Request Body**:
```json
{
  "rideId": 1,
  "amount": 25400,
  "method": "CARD",
  "currency": "INR"
}
```

**Response** (201 Created):
```json
{
  "sessionId": "cs_test_b1GRWxDuPvf2z2C3d4E5f6G7h8I9jK0lM1nO2pQ3rS",
  "checkoutUrl": "https://checkout.stripe.com/pay/cs_test_b1..."
}
```

**Frontend Usage**:
```javascript
// Redirect user to Stripe checkout
window.location.href = response.checkoutUrl;
```

**Important Notes**:
- Amount is in **paise** (e.g., ₹254 = 25400)
- Only works for rides with status COMPLETED
- Only one payment allowed per ride
- Method options: CARD, UPI, CASH, WALLET, NET_BANKING

**Role Required**: CUSTOMER

---

### 2. Verify Payment Status

```http
POST /api/payment/verify/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (200 OK):
```json
{
  "paymentId": "550e8400-e29b-41d4-a716-446655440000",
  "rideId": 1,
  "userId": 1,
  "amount": 25400,
  "currency": "INR",
  "method": "CARD",
  "status": "PAID",
  "timestamp": "2024-04-15T11:00:00"
}
```

**Possible Statuses**:
- **PENDING**: Payment initiated but not yet completed
- **PAID**: Payment successful
- **FAILED**: Payment failed or expired

**How to Use**:
1. After customer completes Stripe checkout, they're redirected to success page
2. Frontend calls this endpoint to verify and confirm payment
3. Poll this endpoint until status is not PENDING

---

### 3. Get Payment Status

```http
GET /api/payment/status/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (200 OK):
```json
{
  "paymentId": "550e8400-e29b-41d4-a716-446655440000",
  "rideId": 1,
  "userId": 1,
  "amount": 25400,
  "status": "PAID"
}
```

---

### 4. Get Payment Receipt

```http
GET /api/payment/receipt/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (200 OK):
```json
{
  "paymentId": "550e8400-e29b-41d4-a716-446655440000",
  "rideId": 1,
  "userId": 1,
  "amount": 25400,
  "currency": "INR",
  "method": "CARD",
  "status": "PAID",
  "timestamp": "2024-04-15T11:00:00"
}
```

---

### 5. Retry Failed Payment

```http
POST /api/payment/retry/{rideId}
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (201 Created):
```json
{
  "sessionId": "cs_test_new_session_id",
  "checkoutUrl": "https://checkout.stripe.com/pay/cs_test_..."
}
```

**When to Use**: If previous payment failed or expired

---

## Rating & Feedback API

**Service**: RATING-SERVICE (via Gateway)  
**Base URL**: `http://localhost:9090/api/ratings`  
**Auth Required**: Yes

### 1. Give Rating to Driver

```http
POST /api/ratings
Authorization: Bearer <accessToken>
X-User-Id: 1
Content-Type: application/json
```

**Request Body**:
```json
{
  "rideId": 1,
  "driverId": 2,
  "stars": 5,
  "feedback": "Great service! Very professional driver."
}
```

**Response** (200 OK):
```json
{
  "ratingId": 1,
  "rideId": 1,
  "customerName": "John Doe",
  "driverName": "Ravi Kumar",
  "stars": 5,
  "feedback": "Great service! Very professional driver.",
  "createdAt": "2024-04-15T11:05:00"
}
```

**Validation**:
- Stars: 1-5 (required)
- Feedback: Max 500 characters (optional)
- Can only rate a ride ONCE
- Ride must be COMPLETED
- Customer must be the one who booked the ride

**Role Required**: CUSTOMER

---

### 2. Get Ratings for a Driver

```http
GET /api/ratings/driver/{driverId}
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
[
  {
    "ratingId": 1,
    "rideId": 1,
    "customerName": "John Doe",
    "driverName": "Ravi Kumar",
    "stars": 5,
    "feedback": "Great service!"
  },
  {
    "ratingId": 2,
    "rideId": 3,
    "customerName": "Jane Smith",
    "driverName": "Ravi Kumar",
    "stars": 4,
    "feedback": "Good, but took wrong route."
  }
]
```

---

### 3. Get Driver Average Rating

```http
GET /api/ratings/driver/{driverId}/average
Authorization: Bearer <accessToken>
```

**Response** (200 OK):
```json
4.5
```

Returns the average star rating (e.g., 4.5 out of 5)

---

### 4. Get My Ratings (Customer)

```http
GET /api/ratings/my
Authorization: Bearer <accessToken>
X-User-Id: 1
```

**Response** (200 OK):
```json
[
  {
    "ratingId": 1,
    "rideId": 1,
    "customerName": "John Doe",
    "driverName": "Ravi Kumar",
    "stars": 5,
    "feedback": "Great service!"
  },
  {
    "ratingId": 2,
    "rideId": 3,
    "customerName": "John Doe",
    "driverName": "Kumar Raj",
    "stars": 4,
    "feedback": "Good"
  }
]
```

**Role Required**: CUSTOMER

---

## Data Models & Enums

### Role Enum

```
CUSTOMER  - Regular user booking rides
DRIVER    - Driver providing rides
ADMIN     - Administrator managing system
```

### RideStatus Enum

```
REQUESTED    - Ride booked (waiting for driver)
ACCEPTED     - Driver accepted the ride
IN_PROGRESS  - Driver started the trip
COMPLETED    - Driver finished the trip
CANCELLED    - Ride cancelled (by customer)
```

### DriverStatus Enum

```
AVAILABLE  - Driver is ready to accept rides
BUSY       - Driver is currently on a ride
OFFLINE    - Driver is not available
```

### PaymentStatus Enum

```
PENDING   - Payment initiated but not confirmed
PAID      - Payment successful
FAILED    - Payment failed or expired
REFUNDED  - Payment refunded
SUCCESS   - Alternative status for paid
```

### PaymentMethod Enum

```
CARD          - Credit/Debit Card
UPI           - India UPI
WALLET        - Digital Wallet
CASH          - Cash payment
NET_BANKING   - Net Banking
```

### Currency Enum

```
INR  - Indian Rupee
USD  - US Dollar
```

---

## Error Handling

### Standard Error Response Format

All error responses follow this format:

```json
{
  "message": "Error description",
  "status": 400,
  "timestamp": "2024-04-15T10:30:00"
}
```

### HTTP Status Codes

| Code | Meaning | Common Cause |
|------|---------|--------------|
| 200 | OK | Request successful |
| 201 | Created | Resource created successfully |
| 400 | Bad Request | Invalid input or validation error |
| 401 | Unauthorized | Missing or invalid JWT token |
| 403 | Forbidden | User lacks permission for operation |
| 404 | Not Found | Resource not found (user, ride, driver, etc.) |
| 409 | Conflict | Duplicate resource or invalid state transition |
| 500 | Server Error | Backend error |

### Common Error Scenarios

#### 401 Unauthorized
```json
{
  "message": "JWT token is invalid or expired",
  "status": 401
}
```
**Solutions**:
- Check Authorization header format: `Bearer <token>`
- Refresh token if expired: `POST /api/users/refresh`
- Re-login if token is invalid

#### 403 Forbidden
```json
{
  "message": "You don't have permission to perform this action",
  "status": 403
}
```
**Cause**: User role doesn't match required role  
**Example**: CUSTOMER trying to access ADMIN-only endpoint

#### 400 Bad Request
```json
{
  "message": "Rode already completed or cancelled",
  "status": 400
}
```
**Cause**: Invalid operation or state transition  
**Solutions**:
- Check ride status before cancelling
- Verify input validation rules
- Check field formats

#### 404 Not Found
```json
{
  "message": "Ride not found",
  "status": 404
}
```
**Cause**: Resource doesn't exist  
**Solutions**:
- Verify ride/user/driver ID exists
- Check if ID matches authenticated user

---

## Frontend Implementation Guide

### 1. Setup & Configuration

**Install Required Libraries** (Example for React/JavaScript):
```bash
npm install axios
npm install localforage  # for secure token storage
```

**API Configuration**:
```javascript
const API_BASE_URL = 'http://localhost:9090';

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000
});

// Add interceptor to include JWT token in all requests
apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Handle token refresh on 401
apiClient.interceptors.response.use(
  response => response,
  async error => {
    if (error.response?.status === 401) {
      // Try to refresh token
      const refreshToken = localStorage.getItem('refreshToken');
      try {
        const response = await axios.post(
          `${API_BASE_URL}/api/users/refresh`,
          { refreshToken }
        );
        localStorage.setItem('accessToken', response.data.token);
        // Retry original request
        return apiClient.request(error.config);
      } catch {
        // Refresh failed - logout user
        localStorage.removeItem('accessToken');
        localStorage.removeItem('refreshToken');
        window.location.href = '/login';
      }
    }
    return Promise.reject(error);
  }
);
```

### 2. Authentication Flow

**Registration**:
```javascript
async function register(userData) {
  try {
    const response = await apiClient.post('/api/users/register', {
      name: userData.name,
      email: userData.email,
      password: userData.password,
      phone: userData.phone,
      role: userData.role  // CUSTOMER or DRIVER
    });
    return response.data;
  } catch (error) {
    throw error.response?.data?.message || 'Registration failed';
  }
}
```

**Login**:
```javascript
async function login(email, password) {
  try {
    const response = await apiClient.post('/api/users/login', {
      email,
      password
    });
    
    // Store tokens
    localStorage.setItem('accessToken', response.data.token);
    localStorage.setItem('refreshToken', response.data.refreshToken);
    localStorage.setItem('userRole', response.data.role);
    
    return response.data;
  } catch (error) {
    throw error.response?.data?.message || 'Login failed';
  }
}
```

**Logout**:
```javascript
async function logout() {
  try {
    const refreshToken = localStorage.getItem('refreshToken');
    await apiClient.post('/api/users/logout', { refreshToken });
  } finally {
    localStorage.removeItem('accessToken');
    localStorage.removeItem('refreshToken');
    localStorage.removeItem('userRole');
    window.location.href = '/login';
  }
}
```

### 3. Role-Based UI Rendering

```javascript
function renderUI(userRole) {
  if (userRole === 'CUSTOMER') {
    showBookRideButton();
    showMyRidesPage();
    showPaymentPage();
    hideDriverDashboard();
  } else if (userRole === 'DRIVER') {
    showAvailableRidesPage();
    showMyRidesPage();
    showUpdateStatusPage();
    hideCustomerPages();
  } else if (userRole === 'ADMIN') {
    showAdminDashboard();
    showAllDriversPage();
  }
}
```

### 4. Ride Booking (Customer)

```javascript
async function bookRide(pickupLocation, dropoffLocation) {
  try {
    const response = await apiClient.post('/api/rides/book', {
      pickupLocation,
      dropoffLocation
    });
    return response.data;  // Contains rideId and fare
  } catch (error) {
    // Handle error
    alert(error.response?.data?.message || 'Failed to book ride');
  }
}

async function getMyRides() {
  try {
    const response = await apiClient.get('/api/rides/my-rides');
    return response.data;
  } catch (error) {
    alert('Failed to fetch rides');
  }
}

async function cancelRide(rideId) {
  try {
    const response = await apiClient.put(`/api/rides/cancel/${rideId}`);
    return response.data;
  } catch (error) {
    alert(error.response?.data?.message || 'Cannot cancel this ride');
  }
}
```

### 5. Driver Features

```javascript
async function acceptRide(rideId) {
  try {
    const response = await apiClient.put(`/api/rides/accept/${rideId}`);
    return response.data;
  } catch (error) {
    alert(error.response?.data?.message || 'Cannot accept this ride');
  }
}

async function updateRideStatus(rideId, newStatus) {
  try {
    const response = await apiClient.put(`/api/rides/status/${rideId}`, {
      status: newStatus  // IN_PROGRESS or COMPLETED
    });
    return response.data;
  } catch (error) {
    alert(error.response?.data?.message || 'Cannot update status');
  }
}

async function getAvailableRides() {
  try {
    const response = await apiClient.get('/api/rides/available');
    return response.data;
  } catch (error) {
    alert('Failed to fetch available rides');
  }
}
```

### 6. Payment Integration with Stripe

```javascript
async function initiatePayment(rideId, amount) {
  try {
    const response = await apiClient.post('/api/payment/checkout', {
      rideId,
      amount: amount * 100,  // Convert to paise
      method: 'CARD',
      currency: 'INR'
    });
    
    // Redirect to Stripe checkout
    window.location.href = response.data.checkoutUrl;
  } catch (error) {
    alert(error.response?.data?.message || 'Payment initiation failed');
  }
}

// After Stripe redirects back (success page)
async function verifyPayment(rideId) {
  try {
    const response = await apiClient.post(`/api/payment/verify/${rideId}`);
    
    if (response.data.status === 'PAID') {
      alert('Payment successful!');
      showRatingForm();
    } else if (response.data.status === 'PENDING') {
      // Poll again after delay
      setTimeout(() => verifyPayment(rideId), 2000);
    } else {
      alert('Payment failed. Try again.');
    }
  } catch (error) {
    alert('Failed to verify payment');
  }
}
```

### 7. Rating System

```javascript
async function rateDriver(rideId, driverId, stars, feedback) {
  try {
    const response = await apiClient.post('/api/ratings', {
      rideId,
      driverId,
      stars,  // 1-5
      feedback  // optional
    });
    return response.data;
  } catch (error) {
    alert(error.response?.data?.message || 'Failed to submit rating');
  }
}

async function getDriverAverageRating(driverId) {
  try {
    const response = await apiClient.get(`/api/ratings/driver/${driverId}/average`);
    return response.data;  // Returns number like 4.5
  } catch (error) {
    console.error('Failed to fetch rating');
  }
}
```

### 8. Error Handling Patterns

```javascript
// Generic error handler
function handleApiError(error) {
  if (error.response) {
    // Server responded with error status
    const status = error.response.status;
    const message = error.response.data?.message;
    
    if (status === 401) {
      // Unauthorized - token issue
      // Handled by interceptor already
    } else if (status === 403) {
      // Forbidden - permission issue
      alert('You do not have permission for this action');
    } else if (status === 404) {
      // Not found
      alert('Resource not found');
    } else if (status === 400) {
      // Validation error
      alert(message || 'Invalid input');
    } else {
      alert(message || 'Something went wrong');
    }
  } else if (error.request) {
    // Request made but no response
    alert('Network error - please check your connection');
  } else {
    // Error setting up request
    alert('Error: ' + error.message);
  }
  
  throw error;
}
```

---

## Complete User Journeys

### Journey 1: Customer Books and Pays for Ride

```javascript
// Step 1: Register
await register({
  name: 'John Doe',
  email: 'john@example.com',
  password: 'Pass@12345',
  phone: '9876543210',
  role: 'CUSTOMER'
});

// Step 2: Login
const authData = await login('john@example.com', 'Pass@12345');
// Token stored in localStorage

// Step 3: Book a ride
const ride = await bookRide('MG Road', 'T Nagar');
// ride.rideId = 1, ride.fare = 254.00

// Step 4: Wait for driver to accept (poll periodically)
let rideDetails = await getRideById(ride.rideId);
// When rideDetails.status === 'ACCEPTED', show driver info

// Step 5: Wait for ride completion
rideDetails = await getRideById(ride.rideId);
// When rideDetails.status === 'COMPLETED'

// Step 6: Make payment
await initiatePayment(ride.rideId, ride.fare);
// Redirected to Stripe
// After payment, verify on callback page
await verifyPayment(ride.rideId);

// Step 7: Rate driver
await rateDriver(
  ride.rideId,
  rideDetails.driverId,
  5,
  'Excellent ride!'
);
```

### Journey 2: Driver Accepts and Completes Ride

```javascript
// Step 1: Register as Driver
await register({
  name: 'Ravi Kumar',
  email: 'ravi@example.com',
  password: 'Pass@12345',
  phone: '9876543210',
  role: 'DRIVER'
});

// Step 2: Login
const authData = await login('ravi@example.com', 'Pass@12345');

// Step 3: Create driver profile
await createDriverProfile({
  licenseNumber: 'TN01 2024 1234',
  vehicle: {
    vehicleNumber: 'TN01AB1234',
    model: 'Swift Dzire',
    type: 'Sedan'
  }
});

// Step 4: Set status to AVAILABLE
await updateDriverStatus('AVAILABLE');

// Step 5: Poll for available rides
const availableRides = await getAvailableRides();

// Step 6: Accept a ride
const acceptedRide = await acceptRide(availableRides[0].rideId);

// Step 7: Update status to IN_PROGRESS
await updateRideStatus(acceptedRide.rideId, 'IN_PROGRESS');

// Step 8: Complete the ride
await updateRideStatus(acceptedRide.rideId, 'COMPLETED');

// Step 9: Set status back to AVAILABLE
await updateDriverStatus('AVAILABLE');
```

---

## Postman Collection Examples

### Import URL Format

For all requests: `http://localhost:9090/api/{service}/{endpoint}`

### Request Examples with cURL

#### Register
```bash
curl -X POST http://localhost:9090/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "John Doe",
    "email": "john@example.com",
    "password": "Pass@12345",
    "phone": "9876543210",
    "role": "CUSTOMER"
  }'
```

#### Login
```bash
curl -X POST http://localhost:9090/api/users/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "Pass@12345"
  }'
```

#### Book Ride
```bash
curl -X POST http://localhost:9090/api/rides/book \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "pickupLocation": "MG Road, Chennai",
    "dropoffLocation": "T Nagar, Chennai"
  }'
```

#### Get Available Rides
```bash
curl -X GET http://localhost:9090/api/rides/available \
  -H "Authorization: Bearer YOUR_TOKEN_HERE"
```

#### Accept Ride
```bash
curl -X PUT http://localhost:9090/api/rides/accept/1 \
  -H "Authorization: Bearer YOUR_TOKEN_HERE"
```

#### Make Payment
```bash
curl -X POST http://localhost:9090/api/payment/checkout \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "rideId": 1,
    "amount": 25400,
    "method": "CARD",
    "currency": "INR"
  }'
```

#### Rate Driver
```bash
curl -X POST http://localhost:9090/api/ratings \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "rideId": 1,
    "driverId": 2,
    "stars": 5,
    "feedback": "Excellent service!"
  }'
```

---

## Quick Reference

### Base URL
```
http://localhost:9090
```

### Headers Required for Protected Routes
```
Authorization: Bearer <accessToken>
Content-Type: application/json
```

### Service Mapping
| Service | Gateway Path | Direct Port |
|---------|-------------|------------|
| User Management | `/api/users/**` | :8081 |
| Ride Booking | `/api/rides/**` | :8083 |
| Driver Management | `/api/drivers/**` | :8082 |
| Payment | `/api/payment/**` | :8084 |
| Ratings | `/api/ratings/**` | :8085 |

### Common Status Codes
- `200` ✅ Success
- `201` ✅ Created
- `400` ❌ Bad Request
- `401` ❌ Unauthorized (token issue)
- `403` ❌ Forbidden (permission issue)
- `404` ❌ Not Found
- `500` ❌ Server Error

### Token Management
- **Access Token**: Short-lived, use in every request
- **Refresh Token**: Long-lived, use to get new access token
- **Always store securely** (localStorage or secure storage)
- **Auto-refresh** when access token expires

### Enums to Remember
- **Roles**: CUSTOMER, DRIVER, ADMIN
- **Ride Status**: REQUESTED → ACCEPTED → IN_PROGRESS → COMPLETED
- **Driver Status**: AVAILABLE, BUSY, OFFLINE
- **Payment Methods**: CARD, UPI, CASH, WALLET, NET_BANKING

---

## Support & Troubleshooting

### Issue: 401 Unauthorized
- ✅ Check token format: `Bearer <token>`
- ✅ Verify token not expired
- ✅ Use refresh endpoint if expired
- ✅ Re-login if invalid

### Issue: 403 Forbidden  
- ✅ Check your user role
- ✅ Verify endpoint requires that role
- ✅ Example: CUSTOMER can't access ADMIN endpoints

### Issue: CORS Errors
- ✅ Ensure requests go through gateway (port 9090)
- ✅ Don't call services directly

### Issue: Payment Not Processing
- ✅ Ensure ride is COMPLETED
- ✅ Verify amount is in paise (multiply by 100)
- ✅ Check if payment already made for this ride

---

**Last Updated**: May 10, 2026  
**API Version**: 1.0.0  
**Status**: Production Ready ✅

