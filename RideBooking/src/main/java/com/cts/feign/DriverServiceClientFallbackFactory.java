package com.cts.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class DriverServiceClientFallbackFactory implements FallbackFactory<DriverServiceClient> {

    @Override
    public DriverServiceClient create(Throwable cause) {
        return (userId, status) ->
                log.warn("Driver status update failed for userId={}, status={}: {}",
                        userId, status, cause.getMessage());
    }
}