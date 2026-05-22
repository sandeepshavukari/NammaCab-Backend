package com.cts.payment.repository;

import com.cts.payment.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, String> {

//    select (count(p) > 0) from Payment p where p.rideId = :rideId
    boolean existsByRideId(Long rideId);

//    find latest payment row for this ride + user ordered by timestamp desc limit 1
//    select p from Payment p
//    where p.rideId = :rideId and p.userId = :userId
//    order by p.timestamp desc
    Optional<Payment> findTopByRideIdAndUserIdOrderByTimestampDesc(Long rideId, Long userId);
}
