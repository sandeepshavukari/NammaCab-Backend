# Real Distance Calculation - Architecture Overview

## System Flow Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         USER/CLIENT REQUEST                                 │
│                                                                              │
│  POST /api/rides/book                                                       │
│  {                                                                           │
│    "pickup": "Times Square, Manhattan",                                     │
│    "dropoff": "Central Park, New York"                                      │
│  }                                                                           │
└────────────────────────────────┬──────────────────────────────────────────────┘
                                 │
                                 ▼
        ┌────────────────────────────────────────┐
        │   RideBookingService / Controller      │
        │   - Receives booking request           │
        │   - Extracts pickup & dropoff          │
        └────────────┬──────────────────────────┘
                     │
                     ▼
        ┌────────────────────────────────────────┐
        │  FareCalculationService                │
        │  ① receiveUserLocations()              │
        └────────────┬──────────────────────────┘
                     │
         ┌───────────┴───────────┐
         │                       │
         ▼                       ▼
    ┌──────────────────┐  ┌──────────────────┐
    │ Pickup Location  │  │ Dropoff Location │
    │ "Times Square"   │  │ "Central Park"   │
    └────────┬─────────┘  └────────┬─────────┘
             │                     │
             └──────────┬──────────┘
                        │
                        ▼
      ┌─────────────────────────────────────────┐
      │ LocationGeocodingService.getCoordinates()
      │                                         │
      │ Check if input is coordinates or name? │
      │ - If "40.758,-73.985" → parse & return │
      │ - If "Times Square" → geocode it       │
      └─────────────────┬───────────────────────┘
                        │
              ┌─────────┴──────────┐
              │                    │
         ┌────▼──────────┐   ┌─────▼────────┐
         │ Already       │   │ Call         │
         │ Coordinates?  │   │ Nominatim    │
         │ Yes → return  │   │ API          │
         └────────────────┤   └─────┬───────┘
                          │         │
                    ┌─────┘         │
                    │               │
                    │               ▼
                    │  ┌─────────────────────────────────────┐
                    │  │ NOMINATIM API REQUEST               │
                    │  │ (Geocoding Service)                 │
                    │  │                                     │
                    │  │ GET search?q=Times%20Square&       │
                    │  │ format=json&limit=1                │
                    │  │                                     │
                    │  │ RESPONSE:                           │
                    │  │ {                                   │
                    │  │   "lat": "40.758",                 │
                    │  │   "lon": "-73.985"                 │
                    │  │ }                                   │
                    │  └──────────────┬──────────────────────┘
                    │                 │
                    └─────────────────┘
                        │
            ┌───────────▼────────────────┐
            │ LocationCoordinates Return │
            │ PickupCoords:              │
            │   lat=40.758, lon=-73.985  │
            │                            │
            │ DropoffCoords:             │
            │   lat=40.785, lon=-73.968  │
            └───────────┬────────────────┘
                        │
                        ▼
      ┌─────────────────────────────────────────┐
      │ DistanceCalculationService.              │
      │ calculateDistanceWithFallback()          │
      │                                         │
      │ Priority Chain:                         │
      │ 1️⃣ Try OSRM API                       │
      │ 2️⃣ If fails → Haversine formula       │
      │ 3️⃣ If fails → Simulated calculation  │
      └─────────────────┬───────────────────────┘
                        │
              ┌─────────▼─────────┐
              │                   │
         ┌────▼──────────┐   ┌────▼──────────┐
         │ PRIMARY:      │   │   Fallback:   │
         │ OSRM API      │   │ Haversine     │
         │ (Priority 1)  │   │ Formula       │
         └────┬──────────┘   │ (Priority 2)  │
              │              └────────────────┘
              │
              ▼
    ┌──────────────────────────────────────────┐
    │ OSRM API REQUEST (Routing Service)       │
    │                                          │
    │ GET /route/v1/driving/                   │
    │ -73.985,40.758;-73.968,40.785            │
    │ (OSRM expects: longitude,latitude)       │
    │                                          │
    │ RESPONSE:                                │
    │ {                                        │
    │   "code": "Ok",                          │
    │   "routes": [{                           │
    │     "distance": 3200,    (meters)        │
    │     "duration": 480      (seconds)       │
    │   }]                                     │
    │ }                                        │
    └──────────────────┬───────────────────────┘
                       │
         ┌─────────────▼────────────┐
         │ Convert to kilometers:   │
         │ 3200 meters / 1000       │
         │ = 3.2 km                 │
         └─────────────┬────────────┘
                       │
                       ▼
      ┌─────────────────────────────────────────┐
      │ FareCalculationService.                 │
      │ calculateFare() - Final Step            │
      │                                         │
      │ Formula:                                │
      │ fare = (BASE + distance × RATE) × 100   │
      │                                         │
      │ fare = (50 + 3.2 × 12) × 100           │
      │ fare = (50 + 38.4) × 100                │
      │ fare = 88.4 × 100                       │
      │ fare = 8840 paise                       │
      │       = ₹88.40                          │
      └─────────────────┬───────────────────────┘
                        │
                        ▼
        ┌───────────────────────────────────┐
        │ Return Fare to Controller         │
        │                                   │
        │ {                                 │
        │   "fare": 8840,  (paise)          │
        │   "fareInRupees": 88.40           │
        │ }                                 │
        └───────────────────┬───────────────┘
                            │
                            ▼
        ┌───────────────────────────────────┐
        │ RideBookingService                │
        │ - Save ride with calculated fare  │
        │ - Create database record          │
        │ - Return RideResponse             │
        └───────────────────┬───────────────┘
                            │
                            ▼
        ┌───────────────────────────────────┐
        │ RESPONSE TO CLIENT                │
        │                                   │
        │ HTTP 200 OK                       │
        │ {                                 │
        │   "rideId": 1,                    │
        │   "pickup": "Times Square...",    │
        │   "dropoff": "Central Park...",   │
        │   "fare": 8840,                   │
        │   "status": "REQUESTED"           │
        │ }                                 │
        └───────────────────────────────────┘
```

---

## Component Architecture

```
┌─────────────────────────────────────────────────────────────────░┐
│                         RIDE BOOKING SERVICE                      │
├─────────────────────────────────────────────────────────────────░┤
│                                                                   │
│  ┌──────────────────────┐                                        │
│  │   RideController     │                                        │
│  │  POST /api/rides/book│      HTTP Handler                     │
│  │  - Request validation│                                        │
│  │  - User authentication                                       │
│  └──────────┬───────────┘                                        │
│             │                                                    │
│  ┌──────────▼──────────────────────────────────┐                │
│  │          RideBookingService                  │                │
│  │  - Main business logic                      │                │
│  │  - Coordinates all services                 │                │
│  │  - Saves ride to database                   │                │
│  └──────────┬─────────────────────────────────┘                │
│             │                                                    │
│             │  ┌─────────────────────────────────────────┐      │
│             │  │                                         │      │
│             └─►│  FareCalculationService                 │      │
│                │  - Main entry point                    │      │
│                │  - Orchestrates distance calc          │      │
│                │  - Calculates final fare              │      │
│                │  - Error handling & fallbacks         │      │
│                └────────┬────────┬──────────────────────┘      │
│                         │        │                             │
│          ┌──────────────┘        └──────────────┐             │
│          │                                      │              │
│          ▼                                      ▼              │
│   ┌────────────────────┐            ┌────────────────────┐   │
│   │ LocationGeocoding  │            │   DistanceCalc     │   │
│   │    Service         │            │    Service         │   │
│   │                    │            │                    │   │
│   │ • Convert names    │            │ • Calculate route  │   │
│   │   to coordinates   │            │   distance using   │   │
│   │ • Validate coords  │            │   OSRM API         │   │
│   │ • Call Nominatim   │            │ • Fallback to      │   │
│   │   API              │            │   Haversine        │   │
│   └─────┬──────────────┘            │ • Custom distance  │   │
│         │                           │   algorithms       │   │
│    ┌─────────────────────┐         └────────┬───────────┘   │
│    │ External API Calls  │                  │                |
│    ├─────────────────────┤          ┌───────────────────┐    │
│    │ Nominatim API       │          │ External APIs     │    │
│    │ • Geocoding service │          ├───────────────────┤    │
│    │ • Free/public       │          │ • OSRM API        │    │
│    │ • 3 req/sec limit   │          │ • Route engine    │    │
│    │                     │          │ • Returns: distance
│    │ URL: nom...         │          │   duration, path  │    │
│    │ openstreetmap.org   │          │                   │    │
│    │                     │          │ • Haversine       │    │
│    └─────────────────────┘          │   Calculation     │    │
│                                    │   (fallback)      │    │
│                                    └───────────────────┘    │
│                                                               │
│  ┌──────────────────────────────────────────┐              │
│  │         RestTemplateConfig               │              │
│  │  - HTTP client configuration             │              │
│  │  - Connection timeouts: 5s               │              │
│  │  - Read timeouts: 10s                    │              │
│  │  - Retry logic                           │              │
│  └──────────────────────────────────────────┘              │
│                                                              │
└─────────────────────────────────────────────────────────────░┘
```

---

## Data Flow Sequence

```
1. User Submits Booking
   Input: pickup="Times Square", dropoff="Central Park"

2. FareCalculationService.calculateFare(pickup, dropoff)
   
3. Extract Coordinates (LocationGeocodingService)
   - Check if it's already coordinates format
   - If not, call Nominatim API
   - Get: {lat: 40.758, lon: -73.985}

4. Calculate Distance (DistanceCalculationService)
   - Try OSRM API → SUCCESS
   - Get: 3200 meters = 3.2 km
   
5. Calculate Fare
   - BASE_FARE = 50 paise
   - PER_KM = 12 paise
   - distance_km = 3.2 km
   - fare = (50 + 3.2 × 12) × 100
   - fare = 8840 paise = ₹88.40

6. Return Fare to RideBookingService
   - Save ride record with fare=8840
   - Return response to user with fare

7. Success Response
   {
     "rideId": 1,
     "fare": 8840,
     "status": "REQUESTED"
   }
```

---

## Error Handling Flow

```
FareCalculationService.calculateFare(pickup, dropoff)
│
├─ Try: LocationGeocodingService.getCoordinates()
│  │
│  ├─ SUCCESS → LocationCoordinates ✓
│  │
│  └─ FAIL → Exception
│     │
│     └─ Catch → calculateFareWithFallback()
│        (Uses simulated hash-based calculation)
│        Return fare ✓
│
├─ Try: DistanceCalculationService.calculateDistanceWithFallback()
│  │
│  ├─ Try OSRM API
│  │  │
│  │  ├─ SUCCESS → Real distance ✓
│  │  │
│  │  └─ FAIL (timeout/error)
│  │     │
│  │     └─ Try Haversine formula
│  │        │
│  │        ├─ SUCCESS → Approx distance ✓
│  │        │
│  │        └─ FAIL
│  │           │
│  │           └─ Try Simulated
│  │              └─ Return simulated distance ✓
│  │
│  └─ Return distance (from any priority level)
│
└─ Calculate & Return Fare ✓
```

---

## Technology Stack

```
┌─────────────────────────────────────────────────┐
│             RIDE BOOKING SERVICE                │
├─────────────────────────────────────────────────┤
│ Language: Java 17                               │
│ Framework: Spring Boot 3.2.5                    │
│ HTTP Client: RestTemplate (Spring)              │
│ Serialization: Jackson (JSON)                   │
│ Database: MySQL (for ride persistence)          │
│ Service Registry: Eureka                        │
│ Authentication: JWT (via API Gateway)           │
└─────────────────────────────────────────────────┘
          ▲
          │ (uses RestTemplate for external calls)
          │
┌─────────────────────────────────────────────────┐
│      EXTERNAL SERVICES (PUBLIC APIs)            │
├─────────────────────────────────────────────────┤
│ 1. Nominatim Geocoding API                      │
│    • Provider: OpenStreetMap Foundation         │
│    • Purpose: Location → Coordinates            │
│    • Rate Limit: 3 requests/second              │
│    • Auth: None (public)                        │
│                                                  │
│ 2. OSRM Routing API                             │
│    • Provider: Project OSRM                     │
│    • Purpose: Distance calculation              │
│    • Rate Limit: Distributed/unlimitied         │
│    • Auth: None (public)                        │
└─────────────────────────────────────────────────┘
```

---

## Deployment Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    API GATEWAY (9090)                       │
│                  (Spring Cloud Gateway)                     │
└────────────┬────────────────────────────────────────────────┘
             │
             │ Route: /api/rides/**
             │
             ▼
┌─────────────────────────────────────────────────────────────┐
│              RIDE BOOKING SERVICE (8083)                    │
│                   [This service]                            │
│                                                              │
│  ┌──────────────────────────────────────────────────┐      │
│  │ • RideController (REST endpoints)               │      │
│  │ • RideBookingService (business logic)           │      │
│  │ • FareCalculationService (fare calc)            │      │
│  │ • LocationGeocodingService (geocoding)          │      │
│  │ • DistanceCalculationService (routing)          │      │
│  └──────────────────────────────────────────────────┘      │
└─────────┬──────────────────────┬──────────────────────────┘
          │                      │
    ┌─────▼──────┐         ┌─────▼─────────┐
    │   MySQL    │         │   Eureka      │
    │  Database  │         │   Registry    │
    │            │         │               │
    │  • Rides   │         │ Service       │
    │  • Users   │         │ Discovery     │
    └────────────┘         └───────────────┘
                                    │
                                    │ (service lookup)
                    ┌───────────────┼───────────────┐
                    │               │               │
                    ▼               ▼               ▼
            ┌──────────────┐  ┌──────────────┐  ┌──────────────┐
            │ AUTH-SERVICE │  │ PAYMENT-SERV │  │ DRIVER-SERV  │
            │   (8081)     │  │    (8084)    │  │   (8082)     │
            └──────────────┘  └──────────────┘  └──────────────┘
          
             ┌────────────────────────────────┐
             │  EXTERNAL SERVICES (Internet)  │
             ├────────────────────────────────┤
             │ • Nominatim API (geocoding)    │
             │ • OSRM API (routing)           │
             └────────────────────────────────┘
```

---

## Files Organization

```
RideBooking/
├── src/main/java/com/cts/
│   ├── controller/
│   │   └── RideController.java         (REST endpoints)
│   │
│   ├── service/
│   │   ├── RideBookingService.java     (Main business logic)
│   │   ├── FareCalculationService.java (Fare calculation)
│   │   ├── LocationGeocodingService.java (NEW - Geocoding)
│   │   ├── DistanceCalculationService.java (NEW - Distance)
│   │   └── FareCalculationService.java (Modified)
│   │
│   ├── dto/
│   │   ├── RideResponse.java           (Ride DTO)
│   │   ├── LocationCoordinates.java    (NEW - Coordinates DTO)
│   │   ├── RouteResponse.java          (NEW - OSRM response)
│   │   └── GeocodingResponse.java      (NEW - Nominatim response)
│   │
│   ├── entity/
│   │   └── Ride.java                   (Database entity)
│   │
│   ├── config/
│   │   ├── SecurityConfig.java         (Auth configuration)
│   │   ├── SwaggerConfig.java          (API docs)
│   │   └── RestTemplateConfig.java     (NEW - HTTP client config)
│   │
│   └── RideBookingServiceApplication.java
│
├── src/main/resources/
│   ├── application.properties          (Config)
│   └── application-dev.properties      (Dev config)
│
└── pom.xml                             (Maven dependencies)
```

---

This architecture ensures:
✅ **Real distance calculations** using OSM data
✅ **No external dependencies** (free public APIs)
✅ **Graceful degradation** with fallback strategies
✅ **Scalable design** with service separation
✅ **Production ready** with error handling

