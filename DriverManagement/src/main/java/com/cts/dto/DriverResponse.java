package com.cts.dto;

import com.cts.entity.DriverStatus;
import com.cts.entity.Vehicle;
import com.cts.entity.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DriverResponse {
    private Long driverId;
    private Long authUserId;
    // Fetched from UserManagement via Feign Client
    private String name;
    private String email;
    private String phone;
    // Driver specific fields
    private String licenseNumber;
    private Vehicle vehicle;
    private DriverStatus status;
    private VerificationStatus verificationStatus;
}