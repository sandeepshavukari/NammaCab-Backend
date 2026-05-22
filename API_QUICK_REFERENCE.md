# API Quick Reference Sheet

**Cab Booking Management System** | Fast Lookup for Endpoints

---

## 🔗 Gateway Entry Point
```
http://localhost:9090
```

---

## 📋 All API Endpoints

### 👤 USER MANAGEMENT (`/api/users`)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/register` | ❌ | Register new user |
| POST | `/login` | ❌ | Login → get JWT + refresh token |
| GET | `/profile` | ✅ | Get my profile |
| POST | `/forgot-password` | ❌ | Send password reset email |
| POST | `/reset-password` | ❌ | Reset password with token |
| POST | `/refresh` | ❌ | Get new access token |
| POST | `/logout` | ✅ | Logout single device |
| POST | `/logout-all` | ✅ | Logout all devices |

---

### 🚗 RIDE MANAGEMENT (`/api/rides`)

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `/book` | CUSTOMER | Book new ride |
| GET | `/available` | DRIVER | Get rides waiting for driver |
| PUT | `/accept/{id}` | DRIVER | Accept a ride |
| PUT | `/status/{id}` | DRIVER | Update to IN_PROGRESS/COMPLETED |
| PUT | `/cancel/{id}` | CUSTOMER | Cancel own ride |
| GET | `/my-rides` | CUSTOMER | Get my bookings |
| GET | `/my-rides/driver` | DRIVER | Get my assigned rides |
| GET | `/{id}` | ✅ | Get ride details |
| PUT | `/assign/{id}` | ADMIN | Assign driver to ride |

**Possible Status**: REQUESTED → ACCEPTED → IN_PROGRESS → COMPLETED

---

### 🚕 DRIVER MANAGEMENT (`/api/drivers`)

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `/profile` | DRIVER | Create driver profile |
| GET | `/profile` | DRIVER | Get my profile |
| GET | `/{id}` | ✅ | Get driver details |
| GET | `/available` | ✅ | Get AVAILABLE drivers |
| GET | `` | ADMIN | Get all drivers |
| PUT | `/status` | DRIVER | Update status (AVAILABLE/BUSY/OFFLINE) |

---

### 💳 PAYMENT (`/api/payment`)

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `/checkout` | CUSTOMER | Create Stripe checkout session |
| POST | `/verify/{id}` | CUSTOMER | Verify payment status |
| GET | `/status/{id}` | CUSTOMER | Get current payment status |
| GET | `/receipt/{id}` | CUSTOMER | Get payment receipt |
| POST | `/retry/{id}` | CUSTOMER | Retry failed payment |

---

### ⭐ RATINGS (`/api/ratings`)

| Method | Endpoint | Role | Description |
|--------|----------|------|-------------|
| POST | `` | CUSTOMER | Submit rating for completed ride |
| GET | `/driver/{id}` | ✅ | Get all ratings for driver |
| GET | `/driver/{id}/average` | ✅ | Get driver's average rating |
| GET | `/my` | CUSTOMER | Get my submitted ratings |

---

## 🔐 Headers Format

### Required for Protected Routes
```
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
Content-Type: application/json
```

### Gateway Automatically Injects These
```
X-User-Id: 123
X-User-Role: CUSTOMER
X-User-Email: user@example.com
```

---

## ✅ Public Endpoints (No Auth Needed)
```
POST /api/users/register
POST /api/users/login
POST /api/users/forgot-password
POST /api/users/reset-password
POST /api/users/refresh
```

---

## 📊 HTTP Status Codes

| Code | Status | Meaning |
|------|--------|---------|
| 200 | ✅ OK | Request successful |
| 201 | ✅ Created | Resource created |
| 400 | ❌ Bad Request | Invalid input/validation error |
| 401 | ❌ Unauthorized | Missing/invalid JWT token |
| 403 | ❌ Forbidden | User lacks permission |
| 404 | ❌ Not Found | Resource doesn't exist |
| 500 | ❌ Server Error | Backend error |

---

## 🔑 Key Enums

### Roles
```
CUSTOMER
DRIVER
ADMIN
```

### Ride Status
```
REQUESTED    (booking)
ACCEPTED     (driver accepted)
IN_PROGRESS  (trip started)
COMPLETED    (trip ended)
CANCELLED    (cancelled)
```

### Driver Status
```
AVAILABLE   (ready to accept)
BUSY        (on a ride)
OFFLINE     (not available)
```

### Payment Status
```
PENDING
PAID
FAILED
REFUNDED
```

### Payment Methods
```
CARD
UPI
CASH
WALLET
NET_BANKING
```

---

## 📦 Request/Response Examples

### REGISTRATION
```json
// REQUEST
POST /api/users/register
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "Pass@12345",
  "phone": "9876543210",
  "role": "CUSTOMER"
}

// RESPONSE (200)
"User registered successfully!"
```

### LOGIN
```json
// REQUEST
POST /api/users/login
{
  "email": "john@example.com",
  "password": "Pass@12345"
}

// RESPONSE (200)
{
  "token": "eyJhbGc...",
  "refreshToken": "550e8400-e29b-41d4...",
  "role": "CUSTOMER",
  "message": "Login successful!"
}
```

### BOOK RIDE
```json
// REQUEST
POST /api/rides/book
{
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai"
}

// RESPONSE (200)
{
  "rideId": 1,
  "userId": 1,
  "pickupLocation": "MG Road, Chennai",
  "dropoffLocation": "T Nagar, Chennai",
  "fare": 254.00,
  "status": "REQUESTED",
  "createdAt": "2024-04-15T10:30:00",
  "updatedAt": "2024-04-15T10:30:00"
}
```

### GET AVAILABLE RIDES
```json
// REQUEST
GET /api/rides/available

// RESPONSE (200)
[
  {
    "rideId": 1,
    "userId": 1,
    "pickupLocation": "MG Road, Chennai",
    "dropoffLocation": "T Nagar, Chennai",
    "fare": 254.00,
    "status": "REQUESTED"
  }
]
```

### ACCEPT RIDE
```json
// REQUEST
PUT /api/rides/accept/1

// RESPONSE (200)
{
  "rideId": 1,
  "driverId": 2,
  "status": "ACCEPTED",
  "fare": 254.00
}
```

### UPDATE RIDE STATUS
```json
// REQUEST
PUT /api/rides/status/1
{
  "status": "IN_PROGRESS"
}

// RESPONSE (200)
{
  "rideId": 1,
  "status": "IN_PROGRESS",
  "updatedAt": "2024-04-15T10:40:00"
}
```

### CREATE DRIVER PROFILE
```json
// REQUEST
POST /api/drivers/profile
{
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  }
}

// RESPONSE (200)
{
  "driverId": 1,
  "authUserId": 2,
  "name": "Ravi Kumar",
  "licenseNumber": "TN01 2024 1234",
  "vehicle": {
    "vehicleNumber": "TN01AB1234",
    "model": "Swift Dzire",
    "type": "Sedan"
  },
  "status": "OFFLINE"
}
```

### PAYMENT CHECKOUT
```json
// REQUEST
POST /api/payment/checkout
{
  "rideId": 1,
  "amount": 25400,
  "method": "CARD",
  "currency": "INR"
}

// RESPONSE (201)
{
  "sessionId": "cs_test_b1GRWxD...",
  "checkoutUrl": "https://checkout.stripe.com/pay/cs_test_b1..."
}
```

### VERIFY PAYMENT
```json
// REQUEST
POST /api/payment/verify/1

// RESPONSE (200)
{
  "paymentId": "550e8400-e29b-41d4...",
  "rideId": 1,
  "amount": 25400,
  "status": "PAID",
  "timestamp": "2024-04-15T11:00:00"
}
```

### SUBMIT RATING
```json
// REQUEST
POST /api/ratings
{
  "rideId": 1,
  "driverId": 2,
  "stars": 5,
  "feedback": "Great service!"
}

// RESPONSE (200)
{
  "ratingId": 1,
  "rideId": 1,
  "customerName": "John Doe",
  "driverName": "Ravi Kumar",
  "stars": 5,
  "feedback": "Great service!",
  "createdAt": "2024-04-15T11:05:00"
}
```

### ERROR RESPONSE
```json
// REQUEST
POST /api/rides/book (with invalid data)

// RESPONSE (400)
{
  "message": "Pickup location must be between 3 and 500 characters",
  "status": 400,
  "timestamp": "2024-04-15T10:30:00"
}
```

---

## 🔄 Common Workflows

### CUSTOMER BOOKING FLOW
1. POST `/users/register` → Register
2. POST `/users/login` → Get JWT
3. POST `/rides/book` → Book ride
4. GET `/rides/{rideId}` → Poll status until "ACCEPTED"
5. GET `/rides/{rideId}` → Poll status until "COMPLETED"
6. POST `/payment/checkout` → Get Stripe URL
7. [User goes to Stripe checkout]
8. POST `/payment/verify/{rideId}` → Verify payment
9. POST `/ratings` → Rate driver

### DRIVER WORKFLOW
1. POST `/users/register` → Register as DRIVER
2. POST `/users/login` → Get JWT
3. POST `/drivers/profile` → Create profile
4. PUT `/drivers/status?status=AVAILABLE` → Go online
5. GET `/rides/available` → Get available rides (poll every 5s)
6. PUT `/rides/accept/{id}` → Accept ride
7. PUT `/rides/status/{id}` → Update to IN_PROGRESS
8. PUT `/rides/status/{id}` → Update to COMPLETED
9. PUT `/drivers/status?status=AVAILABLE` → Go back online

### PAYMENT FLOW
1. Ride must be COMPLETED
2. POST `/payment/checkout` → Get Stripe URL
3. Redirect user to checkout URL
4. User completes payment on Stripe
5. Stripe redirects to `/public/success/{rideId}`
6. POST `/payment/verify/{rideId}` → Verify & poll
7. GET `/payment/receipt/{rideId}` → Get receipt

---

## ⚙️ Configuration

### Environment Variables
```
API_BASE_URL=http://localhost:9090
STRIPE_PUBLISHABLE_KEY=pk_test_your_key
```

### Token Expiration
- Access Token: ~24 hours
- Refresh Token: 7 days

### Automatic Token Refresh
When access token expires, Stripe implementation should:
1. Detect 401 response
2. Call POST `/users/refresh` with refresh token
3. Update stored token
4. Retry original request

---

## 🐛 Debugging Checklist

| Issue | Solution |
|-------|----------|
| 401 Unauthorized | Check token format: `Bearer <token>` |
| Token expired | Call `/users/refresh` endpoint |
| 403 Forbidden | Check user role matches endpoint requirement |
| 404 Not Found | Verify resource ID exists |
| Bad request | Check input validation rules |
| CORS error | Ensure requests go through gateway (9090) |
| Payment fails | Check ride status is COMPLETED |
| Can't accept ride | Check driver status is AVAILABLE |
| Can't cancel ride | Check ride status isn't COMPLETED/CANCELLED |

---

## 📱 Key Implementation Tips

1. **Always use the Gateway** (port 9090), never call services directly
2. **Store both tokens** securely (not in localStorage for production)
3. **Auto-refresh tokens** before expiry using interceptors
4. **Poll for status updates** (not websockets in this implementation)
5. **Validate input** on frontend before sending to API
6. **Handle 401/403** errors gracefully in UI
7. **Display user-friendly error messages** from response.data.message
8. **Amount for payments** must be in smallest unit (paise) × 100
9. **Rating stars** must be 1-5
10. **License number format**: `XX01 1234 5678`
11. **Vehicle number format**: `XX01AA1234`

---

## 🚀 Testing Checklist

- [ ] Register user (all roles)
- [ ] Login successfully
- [ ] Get user profile
- [ ] Refresh token when expired
- [ ] Logout
- [ ] Book a ride
- [ ] Cancel a ride (before accepted)
- [ ] Accept ride as driver
- [ ] Update ride status
- [ ] Create driver profile
- [ ] Update driver status
- [ ] Make payment via Stripe
- [ ] Verify payment
- [ ] Get payment receipt
- [ ] Submit ride rating
- [ ] Get driver ratings
- [ ] Error handling (invalid input, 401, 403, 404)

---

## 📞 Quick Example (Bash/cURL)

### Test Full User Journey
```bash
# 1. Register
REGISTER=$(curl -s -X POST http://localhost:9090/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "John",
    "email": "john@test.com",
    "password": "Pass@12345",
    "phone": "9876543210",
    "role": "CUSTOMER"
  }')

# 2. Login
LOGIN=$(curl -s -X POST http://localhost:9090/api/users/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@test.com",
    "password": "Pass@12345"
  }')

# Extract token (adjust based on JSON parsing tool)
TOKEN=$(echo $LOGIN | grep -o '"token":"[^"]*' | cut -d'"' -f4)
echo "Token: $TOKEN"

# 3. Get Profile
curl -s -X GET http://localhost:9090/api/users/profile \
  -H "Authorization: Bearer $TOKEN" \
  | jq .

# 4. Book Ride
curl -s -X POST http://localhost:9090/api/rides/book \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "pickupLocation": "MG Road",
    "dropoffLocation": "T Nagar"
  }' \
  | jq .
```

---

**Last Updated**: May 10, 2026  
**Version**: 1.0  
**Status**: ✅ Ready for Frontend Development

