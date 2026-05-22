package com.cts.service;

import com.cts.dto.LocationCoordinates;
import com.cts.dto.RouteResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * Service for calculating actual route distance using OSRM (Open Source Routing Machine).
 * OSRM provides free routing using OpenStreetMap data.
 */
@Slf4j
@Service
public class DistanceCalculationService {

    private final RestTemplate restTemplate;
    private static final String OSRM_API_URL = "http://router.project-osrm.org/route/v1/driving";

    public DistanceCalculationService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Calculate actual driving distance between two coordinates using OSRM API.
     *
     * @param pickupCoords pickup location coordinates
     * @param dropoffCoords dropoff location coordinates
     * @return distance in kilometers
     */
    public Double calculateDistance(LocationCoordinates pickupCoords, LocationCoordinates dropoffCoords) {
        try {
            log.info("Calculating distance from ({}, {}) to ({}, {})",
                    pickupCoords.getLatitude(), pickupCoords.getLongitude(),
                    dropoffCoords.getLatitude(), dropoffCoords.getLongitude());

            // OSRM expects coordinates in format: longitude,latitude
            String url = String.format("%s/%s,%s;%s,%s?overview=false",
                    OSRM_API_URL,
                    pickupCoords.getLongitude(), pickupCoords.getLatitude(),
                    dropoffCoords.getLongitude(), dropoffCoords.getLatitude());

            RouteResponse response = restTemplate.getForObject(url, RouteResponse.class);

            if (response != null && "Ok".equals(response.getCode()) &&
                    response.getRoutes() != null && !response.getRoutes().isEmpty()) {

                // OSRM returns distance in meters, convert to kilometers
                Double distanceMeters = response.getRoutes().get(0).getDistance();
                Double distanceKm = distanceMeters / 1000.0;

                log.info("Distance calculated: {} km ({} meters)", distanceKm, distanceMeters);
                return distanceKm;
            }

            log.warn("No route found between pickup and dropoff locations");
            throw new RuntimeException("Unable to calculate route distance");

        } catch (Exception e) {
            log.error("Error calculating distance from OSRM API", e);
            throw new RuntimeException("Failed to calculate distance", e);
        }
    }

    /**
     * Calculate distance with fallback to simple distance approximation if API fails.
     *
     * @param pickupCoords pickup location coordinates
     * @param dropoffCoords dropoff location coordinates
     * @param useFallback if true, use Haversine formula as fallback
     * @return distance in kilometers
     */
    public Double calculateDistanceWithFallback(LocationCoordinates pickupCoords,
                                                 LocationCoordinates dropoffCoords,
                                                 boolean useFallback) {
        try {
            return calculateDistance(pickupCoords, dropoffCoords);
        } catch (Exception e) {
            if (useFallback) {
                log.warn("OSRM API failed, using Haversine distance approximation as fallback", e);
                return calculateHaversineDistance(pickupCoords, dropoffCoords);
            }
            throw e;
        }
    }

    /**
     * Calculate approximate distance using Haversine formula (straight-line distance).
     * Use this as fallback when routing API is unavailable.
     *
     * @param coords1 first location coordinates
     * @param coords2 second location coordinates
     * @return distance in kilometers
     */
    private Double calculateHaversineDistance(LocationCoordinates coords1, LocationCoordinates coords2) {
        final int EARTH_RADIUS_KM = 6371;

        double lat1 = Math.toRadians(coords1.getLatitude());
        double lat2 = Math.toRadians(coords2.getLatitude());
        double deltaLat = Math.toRadians(coords2.getLatitude() - coords1.getLatitude());
        double deltaLon = Math.toRadians(coords2.getLongitude() - coords1.getLongitude());

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                Math.cos(lat1) * Math.cos(lat2) *
                        Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double distance = EARTH_RADIUS_KM * c;

        log.info("Haversine distance calculated: {} km", distance);
        return distance;
    }
}

