package com.cts.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Request body for getting a fare quote")
public class FareQuoteRequest {

    @NotBlank(message = "Pickup location is required")
    @Size(min = 3, max = 500, message = "Pickup location must be between 3 and 500 characters")
    @Schema(description = "Pickup location display name or coordinates", example = "MG Road, Chennai")
    private String pickupLocation;

    @NotBlank(message = "Dropoff location is required")
    @Size(min = 3, max = 500, message = "Dropoff location must be between 3 and 500 characters")
    @Schema(description = "Dropoff location display name or coordinates", example = "T Nagar, Chennai")
    private String dropoffLocation;
}

