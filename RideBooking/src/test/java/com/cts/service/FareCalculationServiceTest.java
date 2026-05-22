package com.cts.service;

import com.cts.dto.FareQuoteResponse;
import com.cts.dto.LocationCoordinates;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FareCalculationServiceTest {

    @Mock
    private LocationGeocodingService geocodingService;

    @Mock
    private DistanceCalculationService distanceService;

    @InjectMocks
    private FareCalculationService fareCalculationService;

    private LocationCoordinates pickupCoords;
    private LocationCoordinates dropoffCoords;

    @BeforeEach
    void setUp() {
        pickupCoords = new LocationCoordinates(12.9716, 77.5946, "MG Road, Bengaluru");
        dropoffCoords = new LocationCoordinates(12.9352, 77.6245, "T Nagar, Chennai");
    }

    @Test
    @DisplayName("Should build a fare quote using real route distance")
    void shouldBuildFareQuoteUsingRealDistance() {
        when(geocodingService.getCoordinates("MG Road, Bengaluru")).thenReturn(pickupCoords);
        when(geocodingService.getCoordinates("T Nagar, Chennai")).thenReturn(dropoffCoords);
        when(distanceService.calculateDistance(pickupCoords, dropoffCoords)).thenReturn(3.2);

        FareQuoteResponse response = fareCalculationService.calculateFareQuote(
                "MG Road, Bengaluru",
                "T Nagar, Chennai");

        assertThat(response).isNotNull();
        assertThat(response.getPickupLocation()).isEqualTo("MG Road, Bengaluru");
        assertThat(response.getDropoffLocation()).isEqualTo("T Nagar, Chennai");
        assertThat(response.getPickupCoordinates()).isEqualTo(pickupCoords);
        assertThat(response.getDropoffCoordinates()).isEqualTo(dropoffCoords);
        assertThat(response.getDistanceKm()).isEqualTo(3.2);
        assertThat(response.getDistanceMeters()).isEqualTo(3200L);
        assertThat(response.getBaseFarePaise()).isEqualTo(50L);
        assertThat(response.getPerKmRatePaise()).isEqualTo(12L);
        assertThat(response.getFarePaise()).isEqualTo(8800L);
        assertThat(response.getFareRupees()).isEqualByComparingTo("88.00");
        assertThat(response.getCalculationMethod()).isEqualTo("OSRM");
    }

    @Test
    @DisplayName("Should fall back when geocoding fails")
    void shouldFallbackWhenGeocodingFails() {
        when(geocodingService.getCoordinates(anyString()))
                .thenThrow(new RuntimeException("Location not found"));

        FareQuoteResponse response = fareCalculationService.calculateFareQuote(
                "Unknown pickup",
                "Unknown dropoff");

        assertThat(response).isNotNull();
        assertThat(response.getPickupLocation()).isEqualTo("Unknown pickup");
        assertThat(response.getDropoffLocation()).isEqualTo("Unknown dropoff");
        assertThat(response.getCalculationMethod()).isEqualTo("SIMULATED_FALLBACK");
        assertThat(response.getFarePaise()).isGreaterThan(0L);
        assertThat(response.getFareRupees()).isNotNull();
    }
}


