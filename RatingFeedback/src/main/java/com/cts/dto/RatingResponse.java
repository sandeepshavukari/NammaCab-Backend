package com.cts.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RatingResponse {
    private Long ratingId;
    private Long rideId;
    private String customerName;
    private String driverName;
    private int stars;
    private String feedback;
    private LocalDateTime createdAt;
}