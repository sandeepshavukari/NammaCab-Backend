package com.cts.service;

import com.cts.client.RideClient;
import com.cts.client.UserClient;
import com.cts.dto.RatingRequest;
import com.cts.dto.RatingResponse;
import com.cts.dto.RideResponse;
import com.cts.dto.UserResponse;
import com.cts.entity.Rating;
import com.cts.repository.RatingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class RatingService {

    private final RatingRepository ratingRepository;
    private final RideClient rideClient;
    private final UserClient userClient;

    public RatingService(RatingRepository ratingRepository,
                         RideClient rideClient,
                         UserClient userClient) {
        this.ratingRepository = ratingRepository;
        this.rideClient = rideClient;
        this.userClient = userClient;
    }

    // CUSTOMER gives rating to DRIVER
    public RatingResponse giveRating(RatingRequest request, Long customerId) {
        log.info("Customer {} giving rating for ride {}", customerId, request.getRideId());

        // Check if already rated
        if (ratingRepository.existsByRideIdAndCustomerId(
                request.getRideId(), customerId)) {
            log.warn("Customer {} already rated ride {}", customerId, request.getRideId());
            throw new RuntimeException("You have already rated this ride");
        }

        // Verify ride is COMPLETED via Feign Client
        RideResponse ride = rideClient.getRideById(
                request.getRideId(),
                customerId.toString(),
                "CUSTOMER"
        );

        if (!"COMPLETED".equals(ride.getStatus())) {
            log.warn("Ride {} is not completed yet", request.getRideId());
            throw new RuntimeException("You can only rate a completed ride");
        }

        // Verify customer actually took this ride
        if (!ride.getUserId().equals(customerId)) {
            log.warn("Customer {} did not take ride {}", customerId, request.getRideId());
            throw new RuntimeException("You can only rate your own rides");
        }

        Rating rating = new Rating();
        rating.setRideId(request.getRideId());
        rating.setCustomerId(customerId);
        rating.setDriverId(request.getDriverId());
        rating.setStars(request.getStars());
        rating.setFeedback(request.getFeedback());

        Rating saved = ratingRepository.save(rating);
        log.info("Rating saved successfully for ride {}", request.getRideId());
        return mapToResponse(saved);
    }

    // Get all ratings for a driver
    public List<RatingResponse> getDriverRatings(Long driverId) {
        log.info("Fetching ratings for driver {}", driverId);
        return ratingRepository.findByDriverId(driverId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // Get rating details for a ride
    public RatingResponse getRatingByRideId(Long rideId) {
        log.info("Fetching rating for ride {}", rideId);
        Rating rating = ratingRepository.findByRideId(rideId)
                .orElseThrow(() -> new RuntimeException("Rating not found for ride " + rideId));
        return mapToResponse(rating);
    }

    // Get average rating for a driver
    public Double getDriverAverageRating(Long driverId) {
        log.info("Fetching average rating for driver {}", driverId);
        Double avg = ratingRepository.findAverageStarsByDriverId(driverId);
        return avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0;
    }

    // Get ratings given by a customer
    public List<RatingResponse> getMyRatings(Long customerId) {
        log.info("Fetching ratings given by customer {}", customerId);
        return ratingRepository.findByCustomerId(customerId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private RatingResponse mapToResponse(Rating rating) {
        // Fetch user details from UserManagement via Feign
        UserResponse customer = userClient.getUserById(rating.getCustomerId());
        UserResponse driver = userClient.getUserById(rating.getDriverId());

        return new RatingResponse(
                rating.getRatingId(),
                rating.getRideId(),
                customer.getName(),
                driver.getName(),
                rating.getStars(),
                rating.getFeedback(),
                rating.getCreatedAt()
        );
    }
}