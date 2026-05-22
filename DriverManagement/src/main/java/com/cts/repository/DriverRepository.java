package com.cts.repository;

import com.cts.entity.Driver;
import com.cts.entity.DriverStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {

    Optional<Driver> findByAuthUserId(Long authUserId);

    List<Driver> findByStatus(DriverStatus status);
}