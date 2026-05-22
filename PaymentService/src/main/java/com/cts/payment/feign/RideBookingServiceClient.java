package com.cts.payment.feign;

import com.cts.payment.dto.response.RideResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "RIDE-SERVICE")
public interface RideBookingServiceClient {

    @GetMapping("/api/rides/{rideId}")
    RideResponseDto getRideDetailsById(@PathVariable Long rideId);
}
