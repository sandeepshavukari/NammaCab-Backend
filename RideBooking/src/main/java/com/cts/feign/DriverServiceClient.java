package com.cts.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "DRIVER-SERVICE", fallbackFactory = DriverServiceClientFallbackFactory.class)
public interface DriverServiceClient {

    @PutMapping("/api/drivers/internal/status/{userId}")
    void updateDriverStatus(@PathVariable("userId") Long userId,
                            @RequestParam("status") String status);
}