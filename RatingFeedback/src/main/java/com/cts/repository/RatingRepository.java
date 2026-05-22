package com.cts.repository;

import com.cts.entity.Rating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    List<Rating> findByDriverId(Long driverId);

    List<Rating> findByCustomerId(Long customerId);

    Optional<Rating> findByRideId(Long rideId);

    Optional<Rating> findByRideIdAndCustomerId(Long rideId, Long customerId);

    boolean existsByRideIdAndCustomerId(Long rideId, Long customerId);

    @Query("SELECT AVG(r.stars) FROM Rating r WHERE r.driverId = :driverId")
    Double findAverageStarsByDriverId(Long driverId);
}