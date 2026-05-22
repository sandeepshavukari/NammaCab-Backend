package com.cts.service;

import com.cts.dto.FareQuoteResponse;
import com.cts.dto.LocationCoordinates;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Slf4j
@Service
public class FareCalculationService {

    private final LocationGeocodingService geocodingService;
    private final DistanceCalculationService distanceService;

    // All values are in RUPEES
    private static final long BASE_FARE_RUPEES    = 50L;
    private static final long PER_KM_RATE_RUPEES  = 12L;
    private static final long PLATFORM_FEE_RUPEES = 10L;
    private static final long MINIMUM_FARE_RUPEES = 80L;

    public FareCalculationService(LocationGeocodingService geocodingService,
                                  DistanceCalculationService distanceService) {
        this.geocodingService = geocodingService;
        this.distanceService  = distanceService;
    }

    /**
     * Calculate fare using distance already provided by the client (e.g. from OSRM on frontend).
     * Skips geocoding and OSRM calls entirely when distanceKm is supplied.
     */
    public Long calculateFare(String pickup, String dropoff, Double distanceKm) {
        if (distanceKm != null && distanceKm > 0) {
            log.info("Using client-provided distance {} km — skipping OSRM call", distanceKm);
            return computeFarePaise(distanceKm);
        }
        return calculateFare(pickup, dropoff);
    }

    /**
     * Calculate fare by geocoding the location strings and calling OSRM for road distance.
     */
    public Long calculateFare(String pickup, String dropoff) {
        return calculateFareQuote(pickup, dropoff).getFarePaise();
    }

    /**
     * Full fare quote with distance, duration, and breakdown.
     * Geocodes both locations, calls OSRM, falls back to Haversine if OSRM fails.
     */
    public FareQuoteResponse calculateFareQuote(String pickup, String dropoff) {
        log.info("Calculating fare quote from '{}' to '{}'", pickup, dropoff);

        try {
            LocationCoordinates pickupCoords  = geocodingService.getCoordinates(pickup);
            LocationCoordinates dropoffCoords = geocodingService.getCoordinates(dropoff);

            Double distanceKm;
            String method;
            String notes;

            try {
                distanceKm = distanceService.calculateDistance(pickupCoords, dropoffCoords);
                method     = "OSRM";
                notes      = "Real road distance via OpenStreetMap routing";
            } catch (Exception osrmEx) {
                log.warn("OSRM unavailable, falling back to Haversine", osrmEx);
                distanceKm = distanceService.calculateDistanceWithFallback(pickupCoords, dropoffCoords, true);
                method     = "HAVERSINE_FALLBACK";
                notes      = "OSRM unavailable; straight-line approximation used";
            }

            return buildQuoteResponse(pickup, dropoff, pickupCoords, dropoffCoords,
                    distanceKm, method, notes);

        } catch (Exception e) {
            log.error("Error calculating fare quote from '{}' to '{}'", pickup, dropoff, e);
            return buildFallbackQuote(pickup, dropoff);
        }
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    /** Core formula: ₹50 base + ₹12/km + ₹10 platform fee, minimum ₹80. Returns paise. */
    private long computeFarePaise(double distanceKm) {
        long calculated = BASE_FARE_RUPEES
                + Math.round(distanceKm * PER_KM_RATE_RUPEES)
                + PLATFORM_FEE_RUPEES;
        return Math.max(MINIMUM_FARE_RUPEES, calculated) * 100L;
    }

    private FareQuoteResponse buildQuoteResponse(String pickup,
                                                 String dropoff,
                                                 LocationCoordinates pickupCoords,
                                                 LocationCoordinates dropoffCoords,
                                                 Double distanceKm,
                                                 String method,
                                                 String notes) {
        long farePaise  = computeFarePaise(distanceKm);
        long fareRupees = farePaise / 100L;

        log.info("Fare: ₹{} for {} km ('{}' → '{}')",
                fareRupees, String.format("%.2f", distanceKm), pickup, dropoff);

        return FareQuoteResponse.builder()
                .pickupLocation(pickup)
                .dropoffLocation(dropoff)
                .pickupCoordinates(pickupCoords)
                .dropoffCoordinates(dropoffCoords)
                .distanceKm(distanceKm)
                .distanceMeters(Math.round(distanceKm * 1000))
                .baseFarePaise(BASE_FARE_RUPEES * 100)
                .perKmRatePaise(PER_KM_RATE_RUPEES * 100)
                .farePaise(farePaise)
                .fareRupees(BigDecimal.valueOf(fareRupees))
                .calculationMethod(method)
                .notes(notes)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    /** Last-resort fallback when even geocoding fails. Uses hash-based simulated distance. */
    private FareQuoteResponse buildFallbackQuote(String pickup, String dropoff) {
        log.warn("Using simulated fallback fare for '{}' to '{}'", pickup, dropoff);

        double simulatedKm = Math.abs(pickup.hashCode() - dropoff.hashCode()) % 30 + 3;
        long farePaise     = computeFarePaise(simulatedKm);

        return FareQuoteResponse.builder()
                .pickupLocation(pickup)
                .dropoffLocation(dropoff)
                .distanceKm(simulatedKm)
                .distanceMeters(Math.round(simulatedKm * 1000))
                .baseFarePaise(BASE_FARE_RUPEES * 100)
                .perKmRatePaise(PER_KM_RATE_RUPEES * 100)
                .farePaise(farePaise)
                .fareRupees(BigDecimal.valueOf(farePaise / 100L))
                .calculationMethod("SIMULATED_FALLBACK")
                .notes("Geocoding and routing unavailable; simulated distance used")
                .calculatedAt(LocalDateTime.now())
                .build();
    }
}