# Real Distance Fare Calculation - Implementation Guide

## Overview
The fare calculation system now uses **real route distances** from OpenStreetMap instead of simulated hash-based calculations.

## Architecture

### Components

1. **LocationGeocodingService** - Converts location display names to coordinates
   - Uses Nominatim API (free, no API key needed)
   - Accepts location display names (from OSM) or direct coordinates

2. **DistanceCalculationService** - Calculates route distances
   - Uses OSRM (Open Source Routing Machine) API
   - Free routing service based on OpenStreetMap data
   - Returns actual driving distances
   - Fallback: Haversine formula for straight-line distance

3. **FareCalculationService** - Calculates fare based on distance
   - Uses actual route distance from OSRM
   - Graceful fallback to simulated calculation if APIs fail

4. **RestTemplateConfig** - Configuration for HTTP calls
   - Configures timeouts for external API calls

## How It Works

```
User provides: pickup & dropoff locations (display names or coordinates)
                          ↓
                 LocationGeocodingService
                 (Convert to coordinates)
                          ↓
              DistanceCalculationService
              (Calculate route distance via OSRM)
                          ↓
              FareCalculationService
              (Calculate fare based on distance)
                          ↓
                    Return fare
```

## API Integration Details

### 1. Nominatim Geocoding API
**URL**: `https://nominatim.openstreetmap.org/search`

**Parameters**:
- `q`: Location name/address
- `format`: json
- `limit`: 1

**Example Request**:
```
GET https://nominatim.openstreetmap.org/search?q=Delhi&format=json&limit=1
```

**Example Response**:
```json
[
  {
    "lat": "28.6139",
    "lon": "77.2090",
    "display_name": "Delhi, India"
  }
]
```

### 2. OSRM Routing API
**URL**: `http://router.project-osrm.org/route/v1/driving`

**Format**: `/longitude1,latitude1;longitude2,latitude2`

**Example Request**:
```
GET http://router.project-osrm.org/route/v1/driving/77.2090,28.6139;77.3910,28.5244?overview=false
```

**Example Response**:
```json
{
  "code": "Ok",
  "routes": [
    {
      "distance": 18600,  // in meters
      "duration": 1234    // in seconds
    }
  ]
}
```

## Usage Example

```java
@Service
public class RideBookingService {
    
    private final FareCalculationService fareCalculationService;

    public RideBookingService(FareCalculationService fareCalculationService) {
        this.fareCalculationService = fareCalculationService;
    }

    public void bookRide(String pickup, String dropoff) {
        // Calculate fare based on actual route distance
        Long fareInPaise = fareCalculationService.calculateFare(pickup, dropoff);
        Long fareInRupees = fareInPaise / 100;
        
        System.out.println("Fare: ₹" + fareInRupees);
    }
}
```

## Input Formats

### Display Names (from OpenStreetMap)
```
"Central Park, New York"
"Taj Mahal, Agra, India"
"Times Square, Manhattan"
```

### Direct Coordinates
```
"40.7128,-74.0060"      // latitude,longitude
"28.6139,77.2090"
```

## Fare Calculation Formula

```
Fare (in paise) = (BASE_FARE + distance_km * PER_KM_RATE) * 100

Where:
- BASE_FARE = 50 paise (₹0.50)
- PER_KM_RATE = 12 paise per km (₹0.12 per km)

Example:
- Distance: 10 km
- Fare = (50 + 10 * 12) * 100 = 17000 paise = ₹170
```

## Error Handling

1. **Geocoding Fails**: Exception thrown if location not found
2. **OSRM API Fails**: Falls back to Haversine approximation
3. **Both Fail**: Uses simulated hash-based calculation

## Performance Considerations

- **Timeouts**:
  - Connection timeout: 5 seconds
  - Read timeout: 10 seconds

- **Caching** (Optional enhancement):
  - Cache geocoding results to reduce API calls
  - Consider implementing Redis caching

## Dependencies

- Spring Boot Web
- RestTemplate (configured in RestTemplateConfig)
- Lombok
- Jackson (for JSON serialization)

## Testing the Implementation

```bash
# Test geocoding
curl "https://nominatim.openstreetmap.org/search?q=Delhi&format=json&limit=1"

# Test OSRM routing
curl "http://router.project-osrm.org/route/v1/driving/77.2090,28.6139;77.3910,28.5244?overview=false"

# Test fare calculation via your API
curl -X POST http://localhost:8083/api/rides/book \
  -H "Content-Type: application/json" \
  -d '{
    "pickup": "Times Square, Manhattan",
    "dropoff": "Central Park, New York",
    "pickupTime": "2024-05-12T10:00:00"
  }'
```

## Production Notes

- Nominatim API: ~3 requests per second limit (add caching)
- OSRM API: Distributed load-balanced servers
- Consider hosting private OSRM instance for high-volume use
- OpenRouteService is an alternative with higher rate limits
- Add request caching to reduce API calls by 70-80%

## Future Enhancements

1. **Cache Geocoding Results**
   - Redis cache for location → coordinates mapping
   - TTL: 30 days

2. **Cache Distance Results**
   - Reduce redundant API calls for popular routes
   - TTL: 7 days

3. **Surge Pricing**
   - Apply multiplier during peak hours
   - Integration with demand analytics

4. **Vehicle Type Pricing**
   - Different rates for economy/premium rides
   - Dynamic pricing based on vehicle

5. **Private OSRM Instance**
   - Deploy own OSRM for redundancy
   - Customize routing profiles

