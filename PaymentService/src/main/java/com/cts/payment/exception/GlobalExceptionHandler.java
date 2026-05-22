package com.cts.payment.exception;

import com.cts.payment.dto.ErrorResponseDto;
import com.stripe.exception.StripeException;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidPaymentException.class)
    public ResponseEntity<ErrorResponseDto> handleInvalidPayment(
            InvalidPaymentException ex,
            HttpServletRequest request
    ) {
        HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.BAD_REQUEST;
        String errorCode = ex.getErrorCode() != null ? ex.getErrorCode() : "PAYMENT_ERROR";

        log.warn("InvalidPaymentException: [{}] {} — path={}", errorCode, ex.getMessage(), request.getRequestURI());

        return buildError(status, errorCode, ex.getMessage(), request);
    }

    // Bean validation errors (@Valid on DTOs)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDto> handleValidationErrors(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));

        log.warn("Validation failed: {} — path={}", message, request.getRequestURI());

        return buildError(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request);
    }

    // Feign client errors — downstream service (RIDE-SERVICE) returned 500, 404, etc.
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponseDto> handleFeignException(
            FeignException ex,
            HttpServletRequest request
    ) {
        log.error("FeignException: status={}, message={} — path={}", ex.status(), ex.getMessage(), request.getRequestURI());

        return buildError(
                HttpStatus.BAD_GATEWAY,
                "DOWNSTREAM_ERROR",
                "An error occurred while communicating with a downstream service: " + ex.getMessage(),
                request
        );
    }

    // Stripe API errors
    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ErrorResponseDto> handleStripeException(
            StripeException ex,
            HttpServletRequest request
    ) {
        log.error("Stripe error: [{}] {} — path={}", ex.getCode(), ex.getMessage(), request.getRequestURI());

        return buildError(
                HttpStatus.BAD_GATEWAY,
                "STRIPE_ERROR",
                "Payment gateway error: " + ex.getMessage(),
                request
        );
    }

    // Access denied (@PreAuthorize role mismatch)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponseDto> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request
    ) {
        log.warn("Access denied: {} — path={}", ex.getMessage(), request.getRequestURI());

        return buildError(
                HttpStatus.FORBIDDEN,
                "ACCESS_DENIED",
                "You do not have permission to perform this action",
                request
        );
    }

    // Catch-all for any unhandled exception
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleGenericException(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error("Unhandled exception at path={}: ", request.getRequestURI(), ex);

        return buildError(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "An unexpected error occurred. Please try again later.",
                request
        );
    }

    private ResponseEntity<ErrorResponseDto> buildError(
            HttpStatus status, String errorCode, String message, HttpServletRequest request) {

        ErrorResponseDto error = ErrorResponseDto.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .errorCode(errorCode)
                .message(message)
                .path(request.getRequestURI())
                .build();

        return new ResponseEntity<>(error, status);
    }
}
