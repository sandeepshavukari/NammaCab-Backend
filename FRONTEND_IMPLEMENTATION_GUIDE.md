# Frontend Implementation Quick Start

**For Frontend Developers** | Step-by-Step Setup & Examples

---

## 📦 Prerequisites

- Node.js / JavaScript environment (or any frontend framework)
- Frontend framework: React, Vue, Angular, etc.
- HTTP client: Axios, Fetch API, or similar
- Understanding of REST APIs and JWT

---

## 1️⃣ Basic Setup (JavaScript/React Example)

### Installation

```bash
npm install axios
npm install react-router-dom  # for routing
npm install @stripe/react-stripe-js  # for Stripe integration (optional)
```

### Create API Client

**`src/api/apiClient.js`**:
```javascript
import axios from 'axios';

const API_BASE_URL = process.env.REACT_APP_API_URL || 'http://localhost:9090';

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request Interceptor - Add JWT Token
apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response Interceptor - Handle 401 with Token Refresh
apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;

    // If 401 and not already retried
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true;

      try {
        const refreshToken = localStorage.getItem('refreshToken');
        if (!refreshToken) {
          // No refresh token - need to login again
          window.location.href = '/login';
          return Promise.reject(error);
        }

        // Call refresh endpoint
        const response = await axios.post(`${API_BASE_URL}/api/users/refresh`, {
          refreshToken,
        });

        // Update tokens
        localStorage.setItem('accessToken', response.data.token);
        localStorage.setItem('refreshToken', response.data.refreshToken);

        // Retry original request with new token
        originalRequest.headers.Authorization = `Bearer ${response.data.token}`;
        return apiClient(originalRequest);
      } catch (refreshError) {
        // Refresh failed - logout user
        localStorage.removeItem('accessToken');
        localStorage.removeItem('refreshToken');
        window.location.href = '/login';
        return Promise.reject(refreshError);
      }
    }

    return Promise.reject(error);
  }
);

export default apiClient;
```

---

## 2️⃣ Authentication Services

**`src/services/authService.js`**:
```javascript
import apiClient from '../api/apiClient';

export const authService = {
  
  // Register User
  register: async (userData) => {
    try {
      const response = await apiClient.post('/api/users/register', {
        name: userData.name,
        email: userData.email,
        password: userData.password,
        phone: userData.phone,
        role: userData.role, // CUSTOMER or DRIVER
      });
      return { success: true, message: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Registration failed',
      };
    }
  },

  // Login User
  login: async (email, password) => {
    try {
      const response = await apiClient.post('/api/users/login', {
        email,
        password,
      });

      // Store tokens and user info
      localStorage.setItem('accessToken', response.data.token);
      localStorage.setItem('refreshToken', response.data.refreshToken);
      localStorage.setItem('userRole', response.data.role);
      localStorage.setItem('userEmail', email);

      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Login failed',
      };
    }
  },

  // Logout
  logout: async () => {
    try {
      const refreshToken = localStorage.getItem('refreshToken');
      if (refreshToken) {
        await apiClient.post('/api/users/logout', { refreshToken });
      }
    } catch (error) {
      console.error('Logout error:', error);
    } finally {
      localStorage.removeItem('accessToken');
      localStorage.removeItem('refreshToken');
      localStorage.removeItem('userRole');
      localStorage.removeItem('userEmail');
    }
  },

  // Get Current User Profile
  getProfile: async () => {
    try {
      const response = await apiClient.get('/api/users/profile');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch profile',
      };
    }
  },

  // Forgot Password
  forgotPassword: async (email) => {
    try {
      const response = await apiClient.post('/api/users/forgot-password', {
        email,
      });
      return { success: true, message: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to send reset email',
      };
    }
  },

  // Reset Password
  resetPassword: async (token, newPassword) => {
    try {
      const response = await apiClient.post('/api/users/reset-password', {
        token,
        newPassword,
      });
      return { success: true, message: response.data };
    } catch (error) {
      return {
        success: false,
        message:
          error.response?.data?.message || 'Failed to reset password',
      };
    }
  },

  // Check if user is authenticated
  isAuthenticated: () => {
    return !!localStorage.getItem('accessToken');
  },

  // Get user role
  getUserRole: () => {
    return localStorage.getItem('userRole');
  },
};
```

---

## 3️⃣ Ride Services (Customer)

**`src/services/rideService.js`**:
```javascript
import apiClient from '../api/apiClient';

export const rideService = {
  
  // Book a Ride
  bookRide: async (pickupLocation, dropoffLocation) => {
    try {
      const response = await apiClient.post('/api/rides/book', {
        pickupLocation,
        dropoffLocation,
      });
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to book ride',
      };
    }
  },

  // Get My Rides (Customer)
  getMyRides: async () => {
    try {
      const response = await apiClient.get('/api/rides/my-rides');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch rides',
      };
    }
  },

  // Get My Rides (Driver)
  getMyDriverRides: async () => {
    try {
      const response = await apiClient.get('/api/rides/my-rides/driver');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch rides',
      };
    }
  },

  // Get Ride by ID
  getRideById: async (rideId) => {
    try {
      const response = await apiClient.get(`/api/rides/${rideId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch ride',
      };
    }
  },

  // Cancel Ride
  cancelRide: async (rideId) => {
    try {
      const response = await apiClient.put(`/api/rides/cancel/${rideId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message:
          error.response?.data?.message || 'Cannot cancel this ride',
      };
    }
  },

  // Accept Ride (Driver)
  acceptRide: async (rideId) => {
    try {
      const response = await apiClient.put(`/api/rides/accept/${rideId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Cannot accept this ride',
      };
    }
  },

  // Get Available Rides (Driver)
  getAvailableRides: async () => {
    try {
      const response = await apiClient.get('/api/rides/available');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch available rides',
      };
    }
  },

  // Update Ride Status (Driver)
  updateRideStatus: async (rideId, status) => {
    try {
      const response = await apiClient.put(
        `/api/rides/status/${rideId}`,
        { status }
      );
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to update ride status',
      };
    }
  },
};
```

---

## 4️⃣ Driver Services

**`src/services/driverService.js`**:
```javascript
import apiClient from '../api/apiClient';

export const driverService = {
  
  // Create Driver Profile
  createProfile: async (licenseNumber, vehicle) => {
    try {
      const response = await apiClient.post('/api/drivers/profile', {
        licenseNumber,
        vehicle,
      });
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to create profile',
      };
    }
  },

  // Get My Driver Profile
  getMyProfile: async () => {
    try {
      const response = await apiClient.get('/api/drivers/profile');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch profile',
      };
    }
  },

  // Get Driver by ID
  getDriverById: async (driverId) => {
    try {
      const response = await apiClient.get(`/api/drivers/${driverId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch driver',
      };
    }
  },

  // Update Driver Status
  updateStatus: async (status) => {
    try {
      const response = await apiClient.put('/api/drivers/status', null, {
        params: { status },
      });
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to update status',
      };
    }
  },

  // Get Available Drivers
  getAvailableDrivers: async () => {
    try {
      const response = await apiClient.get('/api/drivers/available');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch drivers',
      };
    }
  },

  // Get All Drivers (Admin)
  getAllDrivers: async () => {
    try {
      const response = await apiClient.get('/api/drivers');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch drivers',
      };
    }
  },
};
```

---

## 5️⃣ Payment Services (Stripe)

**`src/services/paymentService.js`**:
```javascript
import apiClient from '../api/apiClient';

export const paymentService = {
  
  // Create Checkout Session
  createCheckout: async (rideId, amount, method = 'CARD', currency = 'INR') => {
    try {
      const response = await apiClient.post('/api/payment/checkout', {
        rideId,
        amount: Math.round(amount * 100), // Convert to paise
        method,
        currency,
      });
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message:
          error.response?.data?.message ||
          'Failed to create checkout session',
      };
    }
  },

  // Verify Payment
  verifyPayment: async (rideId) => {
    try {
      const response = await apiClient.post(
        `/api/payment/verify/${rideId}`
      );
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to verify payment',
      };
    }
  },

  // Get Payment Status
  getPaymentStatus: async (rideId) => {
    try {
      const response = await apiClient.get(`/api/payment/status/${rideId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch payment status',
      };
    }
  },

  // Get Payment Receipt
  getReceipt: async (rideId) => {
    try {
      const response = await apiClient.get(`/api/payment/receipt/${rideId}`);
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch receipt',
      };
    }
  },

  // Retry Payment
  retryPayment: async (rideId) => {
    try {
      const response = await apiClient.post(
        `/api/payment/retry/${rideId}`
      );
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message:
          error.response?.data?.message || 'Failed to retry payment',
      };
    }
  },

  // Poll for Payment Completion
  pollPaymentStatus: async (rideId, maxAttempts = 30, delayMs = 2000) => {
    for (let attempt = 0; attempt < maxAttempts; attempt++) {
      const result = await paymentService.verifyPayment(rideId);

      if (result.success && result.data.status === 'PAID') {
        return { success: true, data: result.data };
      }

      if (result.success && result.data.status === 'FAILED') {
        return { success: false, message: 'Payment failed' };
      }

      // Wait before next poll
      await new Promise((resolve) => setTimeout(resolve, delayMs));
    }

    return {
      success: false,
      message: 'Payment verification timeout',
    };
  },
};
```

---

## 6️⃣ Rating Services

**`src/services/ratingService.js`**:
```javascript
import apiClient from '../api/apiClient';

export const ratingService = {
  
  // Submit Rating
  submitRating: async (rideId, driverId, stars, feedback = '') => {
    try {
      const response = await apiClient.post('/api/ratings', {
        rideId,
        driverId,
        stars,
        feedback,
      });
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message:
          error.response?.data?.message || 'Failed to submit rating',
      };
    }
  },

  // Get Driver Ratings
  getDriverRatings: async (driverId) => {
    try {
      const response = await apiClient.get(
        `/api/ratings/driver/${driverId}`
      );
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch ratings',
      };
    }
  },

  // Get Driver Average Rating
  getDriverAverageRating: async (driverId) => {
    try {
      const response = await apiClient.get(
        `/api/ratings/driver/${driverId}/average`
      );
      return { success: true, data: response.data }; // Returns number
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch average rating',
        data: 0,
      };
    }
  },

  // Get My Ratings
  getMyRatings: async () => {
    try {
      const response = await apiClient.get('/api/ratings/my');
      return { success: true, data: response.data };
    } catch (error) {
      return {
        success: false,
        message: error.response?.data?.message || 'Failed to fetch my ratings',
      };
    }
  },
};
```

---

## 7️⃣ React Component Examples

### Login Component

**`src/components/LoginPage.jsx`**:
```javascript
import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authService } from '../services/authService';

export function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const handleLogin = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');

    const result = await authService.login(email, password);

    if (result.success) {
      // Redirect based on role
      const role = localStorage.getItem('userRole');
      if (role === 'CUSTOMER') {
        navigate('/dashboard/customer');
      } else if (role === 'DRIVER') {
        navigate('/dashboard/driver');
      } else if (role === 'ADMIN') {
        navigate('/dashboard/admin');
      }
    } else {
      setError(result.message);
    }

    setLoading(false);
  };

  return (
    <div className="login-container">
      <h1>Login</h1>
      <form onSubmit={handleLogin}>
        <input
          type="email"
          placeholder="Email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <input
          type="password"
          placeholder="Password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? 'Logging in...' : 'Login'}
        </button>
      </form>
      {error && <p className="error">{error}</p>}
    </div>
  );
}
```

### Book Ride Component

**`src/components/BookRidePage.jsx`**:
```javascript
import React, { useState } from 'react';
import { rideService } from '../services/rideService';
import { paymentService } from '../services/paymentService';

export function BookRidePage() {
  const [pickup, setPickup] = useState('');
  const [dropoff, setDropoff] = useState('');
  const [loading, setLoading] = useState(false);
  const [rideDetails, setRideDetails] = useState(null);
  const [error, setError] = useState('');

  const handleBookRide = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');

    const result = await rideService.bookRide(pickup, dropoff);

    if (result.success) {
      setRideDetails(result.data);
    } else {
      setError(result.message);
    }

    setLoading(false);
  };

  const handleMakePayment = async () => {
    setLoading(true);
    const paymentResult = await paymentService.createCheckout(
      rideDetails.rideId,
      rideDetails.fare
    );

    if (paymentResult.success) {
      // Redirect to Stripe checkout
      window.location.href = paymentResult.data.checkoutUrl;
    } else {
      setError(paymentResult.message);
    }

    setLoading(false);
  };

  if (rideDetails) {
    return (
      <div className="ride-details">
        <h2>Ride Booked Successfully!</h2>
        <p>Pickup: {rideDetails.pickupLocation}</p>
        <p>Dropoff: {rideDetails.dropoffLocation}</p>
        <p>Fare: ₹{rideDetails.fare}</p>
        <p>Status: {rideDetails.status}</p>
        <button onClick={handleMakePayment} disabled={loading}>
          Proceed to Payment
        </button>
      </div>
    );
  }

  return (
    <div className="book-ride-container">
      <h1>Book a Ride</h1>
      <form onSubmit={handleBookRide}>
        <input
          type="text"
          placeholder="Pickup Location"
          value={pickup}
          onChange={(e) => setPickup(e.target.value)}
          required
        />
        <input
          type="text"
          placeholder="Dropoff Location"
          value={dropoff}
          onChange={(e) => setDropoff(e.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? 'Booking...' : 'Book Ride'}
        </button>
      </form>
      {error && <p className="error">{error}</p>}
    </div>
  );
}
```

### Driver Dashboard Component

**`src/components/DriverDashboard.jsx`**:
```javascript
import React, { useState, useEffect } from 'react';
import { rideService } from '../services/rideService';
import { driverService } from '../services/driverService';

export function DriverDashboard() {
  const [availableRides, setAvailableRides] = useState([]);
  const [myRides, setMyRides] = useState([]);
  const [driverStatus, setDriverStatus] = useState('OFFLINE');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    loadDriverData();
    // Refresh available rides every 5 seconds
    const interval = setInterval(loadAvailableRides, 5000);
    return () => clearInterval(interval);
  }, []);

  const loadDriverData = async () => {
    await loadDriverProfile();
    await loadAvailableRides();
    await loadMyRides();
    setLoading(false);
  };

  const loadDriverProfile = async () => {
    const result = await driverService.getMyProfile();
    if (result.success) {
      setDriverStatus(result.data.status);
    }
  };

  const loadAvailableRides = async () => {
    const result = await rideService.getAvailableRides();
    if (result.success) {
      setAvailableRides(result.data);
    }
  };

  const loadMyRides = async () => {
    const result = await rideService.getMyDriverRides();
    if (result.success) {
      setMyRides(result.data);
    }
  };

  const handleAcceptRide = async (rideId) => {
    const result = await rideService.acceptRide(rideId);
    if (result.success) {
      // Update status to BUSY
      await driverService.updateStatus('BUSY');
      setDriverStatus('BUSY');
      // Refresh rides
      await loadAvailableRides();
      await loadMyRides();
    }
  };

  const handleStatusChange = async (newStatus) => {
    const result = await driverService.updateStatus(newStatus);
    if (result.success) {
      setDriverStatus(newStatus);
    }
  };

  if (loading) return <p>Loading...</p>;

  return (
    <div className="driver-dashboard">
      <h1>Driver Dashboard</h1>

      <div className="status-section">
        <h3>Your Status: {driverStatus}</h3>
        <button onClick={() => handleStatusChange('AVAILABLE')}>
          Go Online
        </button>
        <button onClick={() => handleStatusChange('OFFLINE')}>
          Go Offline
        </button>
      </div>

      <div className="available-rides">
        <h3>Available Rides ({availableRides.length})</h3>
        {availableRides.map((ride) => (
          <div key={ride.rideId} className="ride-card">
            <p>From: {ride.pickupLocation}</p>
            <p>To: {ride.dropoffLocation}</p>
            <p>Fare: ₹{ride.fare}</p>
            <button
              onClick={() => handleAcceptRide(ride.rideId)}
              disabled={driverStatus !== 'AVAILABLE'}
            >
              Accept Ride
            </button>
          </div>
        ))}
      </div>

      <div className="my-rides">
        <h3>My Active Rides</h3>
        {myRides.map((ride) => (
          <div key={ride.rideId} className="ride-card">
            <p>Status: {ride.status}</p>
            <p>Pickup: {ride.pickupLocation}</p>
            <p>Dropoff: {ride.dropoffLocation}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
```

---

## 8️⃣ Environment Variables

**`.env` file**:
```env
REACT_APP_API_URL=http://localhost:9090
REACT_APP_STRIPE_KEY=pk_test_your_stripe_publishable_key
```

---

## 9️⃣ Error Handling Helper

**`src/utils/errorHandler.js`**:
```javascript
export function getErrorMessage(error, defaultMessage = 'Something went wrong') {
  if (error?.response?.data?.message) {
    return error.response.data.message;
  }
  
  if (error?.response?.status === 401) {
    return 'Unauthorized - Please log in again';
  }
  
  if (error?.response?.status === 403) {
    return 'You do not have permission for this action';
  }
  
  if (error?.response?.status === 404) {
    return 'Resource not found';
  }
  
  if (error?.response?.status === 400) {
    return 'Invalid request - Please check your input';
  }
  
  if (error?.response?.status === 500) {
    return 'Server error - Please try again later';
  }
  
  if (error?.message === 'Network Error') {
    return 'Network error - Please check your connection';
  }

  return defaultMessage;
}

export function formatErrorForDisplay(error) {
  return {
    title: 'Error',
    message: getErrorMessage(error),
    type: 'error',
  };
}
```

---

## 🔟 Testing API Endpoints (cURL)

### Test Registration
```bash
curl -X POST http://localhost:9090/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test User",
    "email": "test@example.com",
    "password": "Test@12345",
    "phone": "9876543210",
    "role": "CUSTOMER"
  }'
```

### Test Login
```bash
curl -X POST http://localhost:9090/api/users/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "test@example.com",
    "password": "Test@12345"
  }'
```

Store the returned token, then use it:

### Test Protected Endpoint
```bash
curl -X GET http://localhost:9090/api/users/profile \
  -H "Authorization: Bearer YOUR_TOKEN_HERE"
```

---

## 📚 Learning Path

1. **Understand Authentication**: Read JWT flow in main API_DOCUMENTATION.md
2. **Setup API Client**: Implement apiClient.js with interceptors
3. **Implement Auth Service**: Login, register, logout, profile
4. **Build Role-Based UI**: Render different pages based on user role
5. **Implement Core Features**:
   - For Customers: Book rides, make payments, rate drivers
   - For Drivers: Accept rides, update status
   - For Admins: Manage system
6. **Error Handling**: Use error handler utility for consistent messaging
7. **Testing**: Test each endpoint with cURL or Postman before implementing frontend

---

## 🎯 Common Patterns

### Pagination (if needed)
```javascript
const getMyRidesPage = async (page = 0, size = 10) => {
  // Add to query if backend supports
  const response = await apiClient.get(`/api/rides/my-rides?page=${page}&size=${size}`);
  return response.data;
};
```

### Polling for Status
```javascript
const pollRideStatus = async (rideId, targetStatus, maxAttempts = 30) => {
  for (let i = 0; i < maxAttempts; i++) {
    const ride = await getRideById(rideId);
    if (ride.status === targetStatus) {
      return ride;
    }
    await new Promise(resolve => setTimeout(resolve, 2000)
); // Wait 2 seconds
  }
  throw new Error(`Ride did not reach ${targetStatus} status`);
};
```

### Form Validation
```javascript
const validateBookRideForm = (pickup, dropoff) => {
  if (!pickup || pickup.length < 3) {
    return 'Pickup location must be at least 3 characters';
  }
  if (!dropoff || dropoff.length < 3) {
    return 'Dropoff location must be at least 3 characters';
  }
  return null;
};
```

---

**Happy Coding! 🚀**

