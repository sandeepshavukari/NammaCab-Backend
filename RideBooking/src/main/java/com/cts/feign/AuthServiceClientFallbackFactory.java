package com.cts.feign;

import com.cts.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import com.cts.dto.*;

@Component
public class AuthServiceClientFallbackFactory implements FallbackFactory<AuthServiceClient> {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceClientFallbackFactory.class);

    @Override
    public AuthServiceClient create(Throwable cause) {
        return new AuthServiceClient() {
            @Override
            public UserResponse getUserById(Long userId) {
                log.error("Auth Service unavailable for getUserById. User ID: {}. Reason: {}",
                        userId, cause.getMessage());
                throw new ServiceUnavailableException("Auth Service is currently unavailable. Please try again later.");
            }

            @Override
            public UserResponse getUserByEmail(String email) {
                log.error("Auth Service unavailable for getUserByEmail. Email: {}. Reason: {}",
                        email, cause.getMessage());
                throw new ServiceUnavailableException("Auth Service is currently unavailable. Please try again later.");
            }
        };
    }
}