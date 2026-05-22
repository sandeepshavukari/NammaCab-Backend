package com.cts.payment.controller;

import com.cts.payment.dto.request.PaymentRequestDto;
import com.cts.payment.dto.response.PaymentResponseDto;
import com.cts.payment.dto.response.StripeCheckoutResponseDto;
import com.cts.payment.service.PaymentService;
import com.stripe.exception.StripeException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/payment")
@Tag(name = "Payment Controller", description = "Endpoints for handling payment operations")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @PostMapping("/checkout")
    @Operation(summary = "Initiate payment checkout", description = "Creates a Stripe checkout session for a ride payment")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Checkout session created successfully"),
        @ApiResponse(responseCode = "400", description = "Bad request - invalid payment data"),
        @ApiResponse(responseCode = "401", description = "Unauthorized - user not authenticated"),
        @ApiResponse(responseCode = "500", description = "Internal server error - Stripe exception")
    })
    public ResponseEntity<StripeCheckoutResponseDto> checkout(
            @Valid @RequestBody PaymentRequestDto request,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        StripeCheckoutResponseDto response = paymentService.createCheckoutSession(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAnyRole('CUSTOMER', 'DRIVER')")
    @PostMapping("/verify/{rideId}")
    @Operation(summary = "Verify payment status", description = "Polls Stripe to verify the payment status of a ride")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Payment verification completed"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Ride not found"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<PaymentResponseDto> verifyPayment(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        PaymentResponseDto response = paymentService.verifyPaymentByPolling(rideId, userId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping("/status/{rideId}")
    @Operation(summary = "Get payment status", description = "Retrieves the current payment status of a ride")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Payment status retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Ride not found")
    })
    public ResponseEntity<PaymentResponseDto> paymentStatus(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") Long userId
    ) {
        PaymentResponseDto response = paymentService.getPaymentStatus(rideId, userId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping("/receipt/{rideId}")
    @Operation(summary = "Get payment receipt", description = "Retrieves the payment receipt for a completed payment")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Payment receipt retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Ride not found")
    })
    public ResponseEntity<PaymentResponseDto> paymentReceipt(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") Long userId
    ) {
        PaymentResponseDto response = paymentService.getReceiptByRideId(rideId, userId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @PreAuthorize("hasRole('CUSTOMER')")
    @PostMapping("/retry/{rideId}")
    @Operation(summary = "Retry payment", description = "Retries a failed or expired payment for a ride")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Payment retry initiated successfully"),
        @ApiResponse(responseCode = "400", description = "Bad request"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Ride not found"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<StripeCheckoutResponseDto> retryPayment(
            @PathVariable Long rideId,
            @RequestHeader("X-User-Id") Long userId
    ) throws StripeException {
        StripeCheckoutResponseDto response = paymentService.retryPayment(rideId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

//    TODO: refund logic
//    @PreAuthorize("hasRole('ADMIN')")
//    @PostMapping("/{paymentId}/refund")
//    public ResponseEntity<PaymentResponseDto> paymentRefund(
//            @PathVariable String paymentId
//    ) {
//        return null;
//    }
}
