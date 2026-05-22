package com.cts.payment.dto.response;

import com.cts.payment.enums.RideStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RideResponseDto {

    private Long rideId;
    private Long userId;
    private Long driverId;
    private String pickupLocation;
    private String dropoffLocation;
    private BigDecimal fare;
    private RideStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
