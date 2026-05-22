package com.cts.payment.validation;

import com.cts.payment.dto.response.RideResponseDto;
import com.cts.payment.enums.RideStatus;
import com.cts.payment.exception.InvalidPaymentException;
import com.cts.payment.feign.RideBookingServiceClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class RideValidator {

    private final RideBookingServiceClient rideBookingServiceClient;

    public RideValidator(RideBookingServiceClient rideBookingServiceClient) {
        this.rideBookingServiceClient = rideBookingServiceClient;
    }

    public RideResponseDto validateRide(Long rideId, Long userId) {
        RideResponseDto ride = rideBookingServiceClient.getRideDetailsById(rideId);

        if(ride.getUserId() != null && !ride.getUserId().equals(userId)) {
            throw new InvalidPaymentException(
                    "User is not authorized to make payment for this ride",
                    HttpStatus.FORBIDDEN,
                    "UNAUTHORIZED_PAYMENT_ATTEMPT"
            );
        }

        if (!(ride.getStatus() == RideStatus.COMPLETED || ride.getStatus() == RideStatus.IN_PROGRESS)) {
            throw new InvalidPaymentException(
                    "Payment can only be initiated for IN_PROGRESS or COMPLETED rides",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_RIDE_STATUS"
            );
        }

        return ride;
    }
}
