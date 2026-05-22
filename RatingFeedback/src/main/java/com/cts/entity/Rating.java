package com.cts.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "ratings")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Rating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long ratingId;

    @Column(nullable = false)
    private Long rideId;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private Long driverId;

    @Column(nullable = false)
    private int stars; // 1 to 5

    private String feedback;

    @CreationTimestamp
    private LocalDateTime createdAt;
}