package com.cts.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Response body containing fare quote and route details")
public class FareQuoteResponse {

    @Schema(description = "Pickup location display name or coordinates")
    private String pickupLocation;

    @Schema(description = "Dropoff location display name or coordinates")
    private String dropoffLocation;

    @Schema(description = "Pickup coordinates")
    private LocationCoordinates pickupCoordinates;

    @Schema(description = "Dropoff coordinates")
    private LocationCoordinates dropoffCoordinates;

    @Schema(description = "Route distance in kilometers", example = "3.2")
    private Double distanceKm;

    @Schema(description = "Route distance in meters", example = "3200")
    private Long distanceMeters;

    @Schema(description = "Base fare in paise", example = "50")
    private Long baseFarePaise;

    @Schema(description = "Per kilometer rate in paise", example = "12")
    private Long perKmRatePaise;

    @Schema(description = "Calculated fare in paise", example = "8840")
    private Long farePaise;

    @Schema(description = "Calculated fare in rupees", example = "88.40")
    private BigDecimal fareRupees;

    @Schema(description = "Calculation method used", example = "OSRM")
    private String calculationMethod;

    @Schema(description = "Additional calculation notes")
    private String notes;

    private LocalDateTime calculatedAt;
}

