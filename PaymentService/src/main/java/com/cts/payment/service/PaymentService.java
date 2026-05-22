package com.cts.payment.service;

import com.cts.payment.dto.request.PaymentRequestDto;
import com.cts.payment.dto.response.PaymentResponseDto;
import com.cts.payment.dto.response.StripeCheckoutResponseDto;
import com.stripe.exception.StripeException;

public interface PaymentService {

    StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException;

    PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException;

    PaymentResponseDto getReceiptByRideId(Long rideId, Long userId);

    PaymentResponseDto getPaymentStatus(Long rideId, Long userId);

    StripeCheckoutResponseDto retryPayment(Long rideId, Long userId) throws StripeException;
}
