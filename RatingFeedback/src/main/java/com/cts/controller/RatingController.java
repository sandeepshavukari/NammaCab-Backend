package com.cts.controller;

import com.cts.dto.RatingRequest;
import com.cts.dto.RatingResponse;
import com.cts.service.RatingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ratings")
@Tag(name = "Rating and Feedback", description = "APIs for rating drivers after ride")
public class RatingController {

    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    // CUSTOMER gives rating
    @Operation(summary = "Give rating", description = "Customer rates driver after completed ride")
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<RatingResponse> giveRating(
            @Valid @RequestBody RatingRequest request,
            @RequestHeader("X-User-Id") Long customerId) {
        return ResponseEntity.ok(ratingService.giveRating(request, customerId));
    }

    // Get all ratings for a driver
    @Operation(summary = "Get driver ratings", description = "Get all ratings for a specific driver")
    @GetMapping("/driver/{driverId}")
    public ResponseEntity<List<RatingResponse>> getDriverRatings(
            @PathVariable Long driverId) {
        return ResponseEntity.ok(ratingService.getDriverRatings(driverId));
    }

    // Get average rating for a driver
    @Operation(summary = "Get driver average rating", description = "Get average star rating for a driver")
    @GetMapping("/driver/{driverId}/average")
    public ResponseEntity<Double> getDriverAverageRating(
            @PathVariable Long driverId) {
        return ResponseEntity.ok(ratingService.getDriverAverageRating(driverId));
    }

    // Get rating details for a ride
    @Operation(summary = "Get rating by ride ID", description = "Get rating details for a specific ride")
    @GetMapping("/ride/{rideId}")
    @PreAuthorize("hasRole('DRIVER') or hasRole('CUSTOMER')")
    public ResponseEntity<RatingResponse> getRatingByRideId(
            @PathVariable Long rideId) {
        return ResponseEntity.ok(ratingService.getRatingByRideId(rideId));
    }

    // Get ratings given by logged in customer
    @Operation(summary = "Get my ratings", description = "Get all ratings given by logged in customer")
    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<RatingResponse>> getMyRatings(
            @RequestHeader("X-User-Id") Long customerId) {
        return ResponseEntity.ok(ratingService.getMyRatings(customerId));
    }

    // Get all ratings for logged in driver
    @Operation(summary = "Get my driver ratings", description = "Get all ratings received by logged in driver")
    @GetMapping("/my-driver-ratings")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<List<RatingResponse>> getMyDriverRatings(
            @RequestHeader("X-User-Id") Long driverId) {
        return ResponseEntity.ok(ratingService.getDriverRatings(driverId));
    }

    // Get average rating for logged in driver
    @Operation(summary = "Get my driver average rating", description = "Get average star rating received by logged in driver")
    @GetMapping("/my-driver-ratings/average")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<Double> getMyDriverAverageRating(
            @RequestHeader("X-User-Id") Long driverId) {
        return ResponseEntity.ok(ratingService.getDriverAverageRating(driverId));
    }
}