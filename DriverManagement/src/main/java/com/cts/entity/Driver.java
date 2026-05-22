package com.cts.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "drivers")
@Data
public class Driver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long driverId;

    // THIS links to Auth Service userId
    @Column(nullable = false, unique = true)
    private Long authUserId;

    private String licenseNumber;

    @Embedded
    private Vehicle vehicle;

    @Enumerated(EnumType.STRING)
    private DriverStatus status;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;
}