package com.cts.client;

import com.cts.dto.RideResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "RIDE-SERVICE")
public interface RideClient {

    @GetMapping("/api/rides/{rideId}")
    RideResponse getRideById(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role
    );
}