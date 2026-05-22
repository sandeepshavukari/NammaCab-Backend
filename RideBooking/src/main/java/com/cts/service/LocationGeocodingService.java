package com.cts.service;

import com.cts.dto.GeocodingResponse;
import com.cts.dto.LocationCoordinates;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Service
public class LocationGeocodingService {

    private final RestTemplate restTemplate;
    private static final String NOMINATIM_API_URL = "https://nominatim.openstreetmap.org/search";

    public LocationGeocodingService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public LocationCoordinates geocodeLocation(String displayName) {
        try {
            log.info("Geocoding location: {}", displayName);

            String url = UriComponentsBuilder.fromHttpUrl(NOMINATIM_API_URL)
                    .queryParam("q", displayName)
                    .queryParam("format", "json")
                    .queryParam("limit", 1)
                    .toUriString();

            // Nominatim returns a bare JSON array, not a wrapped object
            GeocodingResponse[] results = restTemplate.getForObject(url, GeocodingResponse[].class);

            if (results != null && results.length > 0) {
                GeocodingResponse loc = results[0];
                LocationCoordinates coordinates = new LocationCoordinates(
                        Double.parseDouble(loc.getLatitude()),
                        Double.parseDouble(loc.getLongitude()),
                        loc.getDisplayName()
                );
                log.info("Geocoded '{}' → lat: {}, lon: {}",
                        displayName, coordinates.getLatitude(), coordinates.getLongitude());
                return coordinates;
            }

            log.warn("No geocoding results for location: {}", displayName);
            throw new RuntimeException("Location not found: " + displayName);

        } catch (Exception e) {
            log.error("Error geocoding location: {}", displayName, e);
            throw new RuntimeException("Failed to geocode location: " + displayName, e);
        }
    }

    public LocationCoordinates getCoordinates(String location) {
        // If already in "lat,lon" format, parse directly without an API call
        if (location.contains(",") && location.matches("-?\\d+\\.?\\d*,-?\\d+\\.?\\d*")) {
            String[] parts = location.split(",");
            try {
                LocationCoordinates coords = new LocationCoordinates(
                        Double.parseDouble(parts[0].trim()),
                        Double.parseDouble(parts[1].trim()),
                        location
                );
                log.info("Parsed coordinates directly from string: {}", location);
                return coords;
            } catch (NumberFormatException e) {
                log.warn("Failed to parse coordinates from '{}', will geocode as address", location);
            }
        }

        return geocodeLocation(location);
    }
}