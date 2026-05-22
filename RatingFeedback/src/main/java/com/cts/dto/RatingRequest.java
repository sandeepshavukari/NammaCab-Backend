package com.cts.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RatingRequest {

    @NotNull(message = "Ride ID is required")
    private Long rideId;

    @NotNull(message = "Driver ID is required")
    private Long driverId;

    @NotNull(message = "Stars is required")
    @Min(value = 1, message = "Minimum rating is 1 star")
    @Max(value = 5, message = "Maximum rating is 5 stars")
    private Integer stars;

    @Size(max = 500, message = "Feedback cannot exceed 500 characters")
    private String feedback;
}