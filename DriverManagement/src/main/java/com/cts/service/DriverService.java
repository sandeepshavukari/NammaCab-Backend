package com.cts.service;

import com.cts.client.UserClient;
import com.cts.dto.DriverRequest;
import com.cts.dto.DriverResponse;
import com.cts.dto.UserResponse;
import com.cts.entity.Driver;
import com.cts.entity.DriverStatus;
import com.cts.entity.VerificationStatus;
import com.cts.repository.DriverRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DriverService {

    private final DriverRepository driverRepository;
    private final UserClient userClient;

    public DriverService(DriverRepository driverRepository, UserClient userClient) {
        this.driverRepository = driverRepository;
        this.userClient = userClient;
    }

    // ── Create driver profile (one-time) ─────────────────────────────────────

    public DriverResponse createDriverProfile(DriverRequest request, Long authUserId) {
        log.info("Creating driver profile for authUserId={}", authUserId);

        if (driverRepository.findByAuthUserId(authUserId).isPresent()) {
            throw new RuntimeException("Driver profile already exists for this user");
        }

        Driver driver = new Driver();
        driver.setAuthUserId(authUserId);
        driver.setLicenseNumber(request.getLicenseNumber());
        driver.setVehicle(request.getVehicle());
        driver.setStatus(DriverStatus.OFFLINE);
        driver.setVerificationStatus(VerificationStatus.PENDING); // new drivers start as PENDING

        Driver saved = driverRepository.save(driver);
        log.info("Driver profile created: driverId={}, authUserId={}", saved.getDriverId(), authUserId);
        return mapToResponse(saved);
    }

    // ── Get own profile ───────────────────────────────────────────────────────

    public DriverResponse getMyProfile(Long authUserId) {
        log.info("Fetching profile for authUserId={}", authUserId);
        Driver driver = findByAuthUserIdOrThrow(authUserId);
        return mapToResponse(driver);
    }

    // ── Get driver by driverId ────────────────────────────────────────────────

    public DriverResponse getDriverById(Long driverId) {
        log.info("Fetching driver by driverId={}", driverId);
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));
        return mapToResponse(driver);
    }

    // ── Get all AVAILABLE drivers ─────────────────────────────────────────────

    public List<DriverResponse> getAvailableDrivers() {
        return driverRepository.findByStatus(DriverStatus.AVAILABLE)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // ── Get all drivers (admin) ───────────────────────────────────────────────

    public List<DriverResponse> getAllDrivers() {
        return driverRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // ── Update driver status ──────────────────────────────────────────────────

    public DriverResponse updateStatus(Long authUserId, DriverStatus status) {
        log.info("Updating status to {} for authUserId={}", status, authUserId);
        Driver driver = findByAuthUserIdOrThrow(authUserId);
        driver.setStatus(status);
        Driver updated = driverRepository.save(driver);
        log.info("Driver status updated: driverId={}, status={}", updated.getDriverId(), status);
        return mapToResponse(updated);
    }

    // ── NEW: Approve driver ───────────────────────────────────────────────────

    public DriverResponse approveDriver(Long driverId) {
        log.info("Admin approving driverId={}", driverId);
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));
        driver.setVerificationStatus(VerificationStatus.APPROVED);
        Driver updated = driverRepository.save(driver);
        log.info("Driver approved: driverId={}", driverId);
        return mapToResponse(updated);
    }

    // ── NEW: Reject driver ────────────────────────────────────────────────────

    public DriverResponse rejectDriver(Long driverId) {
        log.info("Admin rejecting driverId={}", driverId);
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));
        driver.setVerificationStatus(VerificationStatus.REJECTED);
        // Also force them offline so they stop receiving rides
        driver.setStatus(DriverStatus.OFFLINE);
        Driver updated = driverRepository.save(driver);
        log.info("Driver rejected: driverId={}", driverId);
        return mapToResponse(updated);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private Driver findByAuthUserIdOrThrow(Long authUserId) {
        return driverRepository.findByAuthUserId(authUserId)
                .orElseThrow(() -> new RuntimeException("Driver profile not found for userId: " + authUserId));
    }

    private DriverResponse mapToResponse(Driver driver) {
        DriverResponse response = new DriverResponse();
        response.setDriverId(driver.getDriverId());
        response.setAuthUserId(driver.getAuthUserId());
        response.setLicenseNumber(driver.getLicenseNumber());
        response.setVehicle(driver.getVehicle());
        response.setStatus(driver.getStatus());
        response.setVerificationStatus(driver.getVerificationStatus());

        // Fetch name/email/phone from Auth Service via Feign
        try {
            UserResponse user = userClient.getUserById(driver.getAuthUserId());
            response.setName(user.getName());
            response.setEmail(user.getEmail());
            response.setPhone(user.getPhone());
        } catch (Exception e) {
            log.warn("Could not fetch user details for authUserId={}: {}", driver.getAuthUserId(), e.getMessage());
            response.setName("Unknown");
            response.setEmail("");
            response.setPhone("");
        }

        return response;
    }
}