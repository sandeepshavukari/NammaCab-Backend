package com.cts.controller;

import com.cts.dto.DriverRequest;
import com.cts.dto.DriverResponse;
import com.cts.entity.DriverStatus;
import com.cts.service.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/drivers")
@Tag(name = "Driver Management", description = "APIs for managing driver profiles and availability")
public class DriverController {

    private final DriverService service;

    public DriverController(DriverService service) {
        this.service = service;
    }

    @Operation(summary = "Create driver profile", description = "Driver creates their profile with license and vehicle details")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile created successfully"),
            @ApiResponse(responseCode = "400", description = "Profile already exists or validation error"),
            @ApiResponse(responseCode = "403", description = "Only DRIVER role allowed")
    })
    @PostMapping("/profile")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<DriverResponse> createProfile(
            @Valid @RequestBody DriverRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(service.createDriverProfile(request, userId));
    }

    @Operation(summary = "Get my profile", description = "Driver gets their own profile")
    @ApiResponse(responseCode = "200", description = "Profile fetched successfully")
    @GetMapping("/profile")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<DriverResponse> getMyProfile(
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(service.getMyProfile(userId));
    }

    @Operation(summary = "Get driver by ID", description = "Get driver details by driverId - used by other services")
    @GetMapping("/{driverId}")
    public ResponseEntity<DriverResponse> getDriverById(
            @PathVariable Long driverId) {
        return ResponseEntity.ok(service.getDriverById(driverId));
    }

    @Operation(summary = "Get available drivers", description = "Get all drivers with AVAILABLE status")
    @GetMapping("/available")
    public ResponseEntity<List<DriverResponse>> availableDrivers() {
        return ResponseEntity.ok(service.getAvailableDrivers());
    }

    @Operation(summary = "Get all drivers", description = "Admin only - get all drivers")
    @ApiResponse(responseCode = "403", description = "Only ADMIN role allowed")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<DriverResponse>> getAllDrivers() {
        return ResponseEntity.ok(service.getAllDrivers());
    }

    @Operation(summary = "Update driver status", description = "Driver updates their availability status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "404", description = "Driver not found")
    })
    @PutMapping("/status")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<DriverResponse> updateStatus(
            @RequestParam DriverStatus status,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(service.updateStatus(userId, status));
    }
    @Operation(summary = "Internal: update driver status by userId",
            description = "Called by other services — not exposed via gateway")
    @PutMapping("/internal/status/{userId}")
    public ResponseEntity<DriverResponse> updateStatusInternal(
            @PathVariable Long userId,
            @RequestParam DriverStatus status) {
        return ResponseEntity.ok(service.updateStatus(userId, status));
    }
    @Operation(summary = "Approve driver", description = "Admin approves a driver — sets verificationStatus to APPROVED")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Driver approved successfully"),
            @ApiResponse(responseCode = "404", description = "Driver not found"),
            @ApiResponse(responseCode = "403", description = "Only ADMIN role allowed")
    })
    @PutMapping("/{driverId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DriverResponse> approveDriver(@PathVariable Long driverId) {
        return ResponseEntity.ok(service.approveDriver(driverId));
    }

    @Operation(summary = "Reject driver", description = "Admin rejects a driver — sets verificationStatus to REJECTED")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Driver rejected"),
            @ApiResponse(responseCode = "404", description = "Driver not found"),
            @ApiResponse(responseCode = "403", description = "Only ADMIN role allowed")
    })
    @PutMapping("/{driverId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DriverResponse> rejectDriver(@PathVariable Long driverId) {
        return ResponseEntity.ok(service.rejectDriver(driverId));
    }

}