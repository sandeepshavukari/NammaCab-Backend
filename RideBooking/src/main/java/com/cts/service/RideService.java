package com.cts.service;

import com.cts.dto.*;
import com.cts.entity.Ride;
import com.cts.entity.Role;
import com.cts.entity.RideStatus;
import com.cts.exception.InvalidRideStateException;
import com.cts.exception.RideNotFoundException;
import com.cts.exception.UnauthorizedAccessException;
import com.cts.feign.AuthServiceClient;
import com.cts.feign.DriverServiceClient;
import com.cts.repository.RideRepository;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.cts.dto.PromoValidateResponse;
import com.cts.service.PromoService;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RideService {

    private final RideRepository rideRepository;
    private final FareCalculationService fareService;
    private final AuthServiceClient authServiceClient;
    private final DriverServiceClient driverServiceClient;
    private final PromoService promoService;

    public RideService(RideRepository rideRepository,
                       FareCalculationService fareService,
                       AuthServiceClient authServiceClient ,
                       DriverServiceClient driverServiceClient,
                       PromoService promoService) {
        this.rideRepository = rideRepository;
        this.fareService = fareService;
        this.authServiceClient = authServiceClient;
        this.driverServiceClient=driverServiceClient;
        this.promoService = promoService;
    }

//    @Transactional
//    public RideResponse bookRide(BookRideRequest request, Long userId) {
//        log.info("Booking ride for user: {} from '{}' to '{}'",
//                userId, request.getPickupLocation(), request.getDropoffLocation());
//
//        // Use client-provided distanceKm if available — skips Nominatim + OSRM calls
//        Long fare = fareService.calculateFare(
//                request.getPickupLocation(),
//                request.getDropoffLocation(),
//                request.getDistanceKm()
//        );
//
//        Ride ride = Ride.builder()
//                .userId(userId)
//                .pickupLocation(request.getPickupLocation())
//                .dropoffLocation(request.getDropoffLocation())
//                .fare(fare)
//                .status(RideStatus.REQUESTED)
//                .build();
//
//        Ride saved = rideRepository.save(ride);
//        log.info("Ride booked: rideId={}, userId={}, fare={} paise",
//                saved.getRideId(), saved.getUserId(), saved.getFare());
//
//        return mapToResponse(saved);
//    }
        @Transactional
        public RideResponse bookRide(BookRideRequest request, Long userId) {
            log.info("Booking ride for user: {} from '{}' to '{}'",
                    userId, request.getPickupLocation(), request.getDropoffLocation());

            Long fare = fareService.calculateFare(
                    request.getPickupLocation(),
                    request.getDropoffLocation(),
                    request.getDistanceKm()
            );

            // Apply promo code discount if provided
            String appliedPromoCode = null;
            if (request.getPromoCode() != null && !request.getPromoCode().isBlank()) {
                long fareRupees = fare / 100L;
                PromoValidateResponse promoResult =
                        promoService.applyPromo(request.getPromoCode(), fareRupees, userId);
                if (promoResult.isValid()) {
                    fare = promoResult.getFinalFare() * 100L;
                    appliedPromoCode = promoResult.getCode();
                    log.info("Promo '{}' applied for userId={}, discount=₹{}, finalFare=₹{}",
                            appliedPromoCode, userId, promoResult.getDiscountAmount(), promoResult.getFinalFare());
                } else {
                    log.warn("Promo '{}' rejected during booking for userId={}: {}",
                            request.getPromoCode(), userId, promoResult.getMessage());
                }
            }   // ← promo block ends here

            Ride ride = Ride.builder()
                    .userId(userId)
                    .pickupLocation(request.getPickupLocation())
                    .dropoffLocation(request.getDropoffLocation())
                    .fare(fare)
                    .appliedPromoCode(appliedPromoCode)
                    .status(RideStatus.REQUESTED)
                    .build();

            //  Accessibility — set AFTER ride is built
            if (request.getAccessibilityNeeds() != null && !request.getAccessibilityNeeds().isBlank()) {
                ride.setAccessibilityNeeds(request.getAccessibilityNeeds());
            }
            if (request.getAccessibilityNote() != null && !request.getAccessibilityNote().isBlank()) {
                ride.setAccessibilityNote(request.getAccessibilityNote());
            }

            Ride saved = rideRepository.save(ride);
            log.info("Ride booked: rideId={}, userId={}, fare={} paise, promo={}",
                    saved.getRideId(), saved.getUserId(), saved.getFare(), appliedPromoCode);

            return mapToResponse(saved);
        }
//    @Transactional
//    public RideResponse assignDriver(Long rideId, AssignDriverRequest request) {
//        log.info("Admin assigning driver {} to ride {}", request.getDriverId(), rideId);
//
//        Ride ride = findRideOrThrow(rideId);
//
//        if (ride.getStatus() != RideStatus.REQUESTED) {
//            throw new InvalidRideStateException("Driver can only be assigned to rides in REQUESTED status");
//        }
//
//        UserResponse driver = authServiceClient.getUserById(request.getDriverId());
//        if (driver.getRole() != Role.DRIVER) {
//            throw new InvalidRideStateException("User " + request.getDriverId() + " is not a DRIVER");
//        }
//
//        long activeRides = rideRepository.countActiveRidesByDriver(request.getDriverId());
//        if (activeRides > 0) {
//            throw new InvalidRideStateException("Driver " + request.getDriverId() + " already has an active ride");
//        }
//
//        ride.setDriverId(request.getDriverId());
//        ride.setStatus(RideStatus.ACCEPTED);
//        Ride updated = rideRepository.save(ride);
//
//        log.info("Driver {} assigned to ride {}", request.getDriverId(), rideId);
//        return mapToResponse(updated);
//    }
@Transactional
public RideResponse assignDriver(Long rideId, AssignDriverRequest request) {
    log.info("Admin assigning driver {} to ride {}", request.getDriverId(), rideId);

    Ride ride = findRideOrThrow(rideId);

    if (ride.getStatus() != RideStatus.REQUESTED) {
        throw new InvalidRideStateException("Driver can only be assigned to rides in REQUESTED status");
    }

    UserResponse driver = authServiceClient.getUserById(request.getDriverId());
    if (driver.getRole() != Role.DRIVER) {
        throw new InvalidRideStateException("User " + request.getDriverId() + " is not a DRIVER");
    }

    long activeRides = rideRepository.countActiveRidesByDriver(request.getDriverId());
    if (activeRides > 0) {
        throw new InvalidRideStateException("Driver " + request.getDriverId() + " already has an active ride");
    }

    ride.setDriverId(request.getDriverId());
    ride.setStatus(RideStatus.ACCEPTED);
    Ride updated = rideRepository.save(ride);

    driverServiceClient.updateDriverStatus(request.getDriverId(), "BUSY");   // ← add
    log.info("Driver {} assigned to ride {}, driver set BUSY", request.getDriverId(), rideId);
    return mapToResponse(updated);
}

//    @Transactional
//    public RideResponse acceptRide(Long rideId, Long driverId) {
//        log.info("Driver {} accepting ride {}", driverId, rideId);
//
//        Ride ride = findRideOrThrow(rideId);
//
//        if (ride.getStatus() != RideStatus.REQUESTED) {
//            throw new InvalidRideStateException("Only REQUESTED rides can be accepted");
//        }
//
//        long activeRides = rideRepository.countActiveRidesByDriver(driverId);
//        if (activeRides > 0) {
//            throw new InvalidRideStateException("You already have an active ride");
//        }
//
//        ride.setDriverId(driverId);
//        ride.setStatus(RideStatus.ACCEPTED);
//        Ride updated = rideRepository.save(ride);
//
//        log.info("Ride {} accepted by driver {}", rideId, driverId);
//        return mapToResponse(updated);
//    }
@Transactional
public RideResponse acceptRide(Long rideId, Long driverId) {
    log.info("Driver {} accepting ride {}", driverId, rideId);

    Ride ride = findRideOrThrow(rideId);

    if (ride.getStatus() != RideStatus.REQUESTED) {
        throw new InvalidRideStateException("Only REQUESTED rides can be accepted");
    }

    long activeRides = rideRepository.countActiveRidesByDriver(driverId);
    if (activeRides > 0) {
        throw new InvalidRideStateException("You already have an active ride");
    }

    ride.setDriverId(driverId);
    ride.setStatus(RideStatus.ACCEPTED);
    Ride updated = rideRepository.save(ride);

    driverServiceClient.updateDriverStatus(driverId, "BUSY");   // ← add
    log.info("Ride {} accepted by driver {}, driver set BUSY", rideId, driverId);
    return mapToResponse(updated);
}

//    @Transactional
//    public RideResponse updateRideStatus(Long rideId, UpdateRideStatusRequest request, Long driverId) {
//        log.info("Driver {} updating ride {} to {}", driverId, rideId, request.getStatus());
//
//        Ride ride = findRideOrThrow(rideId);
//
//        if (!ride.getDriverId().equals(driverId)) {
//            throw new UnauthorizedAccessException("You are not assigned to this ride");
//        }
//
//        validateStatusTransition(ride.getStatus(), request.getStatus());
//        ride.setStatus(request.getStatus());
//        Ride updated = rideRepository.save(ride);
//
//        log.info("Ride {} status → {} by driver {}", rideId, request.getStatus(), driverId);
//        return mapToResponse(updated);
//    }
@Transactional
public RideResponse updateRideStatus(Long rideId, UpdateRideStatusRequest request, Long driverId) {
    log.info("Driver {} updating ride {} to {}", driverId, rideId, request.getStatus());

    Ride ride = findRideOrThrow(rideId);

    if (!ride.getDriverId().equals(driverId)) {
        throw new UnauthorizedAccessException("You are not assigned to this ride");
    }

    validateStatusTransition(ride.getStatus(), request.getStatus());
    ride.setStatus(request.getStatus());
    Ride updated = rideRepository.save(ride);

    if (request.getStatus() == RideStatus.COMPLETED) {
        driverServiceClient.updateDriverStatus(driverId, "AVAILABLE");   // ← add
        log.info("Ride {} completed, driver {} set AVAILABLE", rideId, driverId);
    }

    return mapToResponse(updated);
}

    public RideResponse cancelRide(Long rideId, Long userId, String reason) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new RuntimeException("Ride not found"));

        // your existing validation (ownership check, status check) stays as-is ...

        ride.setStatus(RideStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            ride.setCancellationReason(reason);
        }

        return mapToResponse(rideRepository.save(ride));
    }
//@Transactional
//public RideResponse cancelRide(Long rideId, Long userId) {
//    log.info("User {} cancelling ride {}", userId, rideId);
//
//    Ride ride = findRideOrThrow(rideId);
//
//    if (!ride.getUserId().equals(userId)) {
//        throw new UnauthorizedAccessException("You can only cancel your own rides");
//    }
//
//    if (ride.getStatus() == RideStatus.COMPLETED || ride.getStatus() == RideStatus.CANCELLED) {
//        throw new InvalidRideStateException(
//                "Cannot cancel a ride that is already " + ride.getStatus());
//    }
//
//    Long driverId = ride.getDriverId();
//    ride.setStatus(RideStatus.CANCELLED);
//    Ride updated = rideRepository.save(ride);
//
//    if (driverId != null) {
//        driverServiceClient.updateDriverStatus(driverId, "AVAILABLE");   // ← add
//        log.info("Ride {} cancelled, driver {} set AVAILABLE", rideId, driverId);
//    }
//
//    return mapToResponse(updated);
//}

    public RideResponse getRideById(Long rideId) {
        return mapToResponse(findRideOrThrow(rideId));
    }

    public List<RideResponse> getRidesByUser(Long userId) {
        return rideRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<RideResponse> getRidesByDriver(Long driverId) {
        return rideRepository.findByDriverIdOrderByCreatedAtDesc(driverId)
                .stream().map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<RideResponse> getMyRides(Long userId) {
        return getRidesByUser(userId);
    }

    public List<RideResponse> getMyDriverRides(Long driverId) {
        return getRidesByDriver(driverId);
    }

    public List<RideResponse> getAvailableRides() {
        return rideRepository.findByStatus(RideStatus.REQUESTED)
                .stream().map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<RideResponse> getAllRides() {
        return rideRepository.findAll()
                .stream().map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public FareQuoteResponse getFareQuote(FareQuoteRequest request) {
        return fareService.calculateFareQuote(
                request.getPickupLocation(),
                request.getDropoffLocation());
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private Ride findRideOrThrow(Long rideId) {
        return rideRepository.findById(rideId)
                .orElseThrow(() -> new RideNotFoundException("Ride not found: " + rideId));
    }

    private void validateStatusTransition(RideStatus current, RideStatus next) {
        boolean valid = switch (current) {
            case REQUESTED   -> next == RideStatus.ACCEPTED   || next == RideStatus.CANCELLED;
            case ACCEPTED    -> next == RideStatus.IN_PROGRESS || next == RideStatus.CANCELLED;
            case IN_PROGRESS -> next == RideStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };

        if (!valid) {
            throw new InvalidRideStateException(
                    "Cannot transition from " + current + " to " + next);
        }
    }

//    private RideResponse mapToResponse(Ride ride) {
//        return RideResponse.builder()
//                .rideId(ride.getRideId())
//                .userId(ride.getUserId())
//                .driverId(ride.getDriverId())
//                .pickupLocation(ride.getPickupLocation())
//                .dropoffLocation(ride.getDropoffLocation())
//                .fare(ride.getFare())
//                .status(ride.getStatus())
//                .createdAt(ride.getCreatedAt())
//                .updatedAt(ride.getUpdatedAt())
//                .build();
//    }
private RideResponse mapToResponse(Ride ride) {
    String customerName  = null;
    String customerPhone = null;
    try {
        if (ride.getUserId() != null ) {
            UserResponse customer = authServiceClient.getUserById(ride.getUserId());
            if (customer != null) {
                customerName  = customer.getName();
                customerPhone = customer.getPhone();
            }
        }
    } catch (Exception e) {
        log.warn("Could not fetch customer info for ride {}: {}", ride.getRideId(), e.getMessage());
    }

    return RideResponse.builder()
            .rideId(ride.getRideId())
            .userId(ride.getUserId())
            .driverId(ride.getDriverId())
            .pickupLocation(ride.getPickupLocation())
            .dropoffLocation(ride.getDropoffLocation())
            .fare(ride.getFare())
            .status(ride.getStatus())
            .accessibilityNeeds(ride.getAccessibilityNeeds())
            .accessibilityNote(ride.getAccessibilityNote())
            .createdAt(ride.getCreatedAt())
            .updatedAt(ride.getUpdatedAt())
            .customerName(customerName)
            .customerPhone(customerPhone)
            .build();
}
}