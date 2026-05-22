package com.cts.payment.service.impl;

import com.cts.payment.dto.request.PaymentRequestDto;
import com.cts.payment.dto.response.PaymentResponseDto;
import com.cts.payment.dto.response.RideResponseDto;
import com.cts.payment.dto.response.StripeCheckoutResponseDto;
import com.cts.payment.enums.PaymentStatus;
import com.cts.payment.exception.InvalidPaymentException;
import com.cts.payment.model.Payment;
import com.cts.payment.repository.PaymentRepository;
import com.cts.payment.service.PaymentService;
import com.cts.payment.stripe.StripeSessionFetcher;
import com.cts.payment.validation.RideValidator;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final StripeSessionFetcher stripeSessionFetcher;
    private final RideValidator rideValidator;

//    @Value("${FRONTEND_URL}")
@Value("${app.frontend-url}")
    private String frontendUrl;

    public PaymentServiceImpl(PaymentRepository paymentRepository,
                              StripeSessionFetcher stripeSessionFetcher,
                              RideValidator rideValidator) {
        this.paymentRepository = paymentRepository;
        this.stripeSessionFetcher = stripeSessionFetcher;
        this.rideValidator = rideValidator;
    }

    @Override
    public StripeCheckoutResponseDto createCheckoutSession(PaymentRequestDto request, Long userId) throws StripeException {

        log.info("Initiating checkout for rideId={}, userId={}", request.getRideId(), userId);

        // Validate ride
        RideResponseDto ride = rideValidator.validateRide(request.getRideId(), userId);

        // Create Stripe session
        Session session = createStripeSession(request, userId, ride);

        // Persist payment
        persistPayment(
                request,
                ride,
                userId,
                session.getId()
        );

        log.info("Checkout session created successfully for rideId={}, userId={}",
                request.getRideId(), userId);

        return new StripeCheckoutResponseDto(
                session.getId(),
                session.getUrl()
        );
    }

    private Session createStripeSession(PaymentRequestDto request, Long userId, RideResponseDto ride) throws StripeException {

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendUrl + "/customer/rides/verify-payment/" + request.getRideId())
                .setCancelUrl(frontendUrl + "/public/cancel/" + request.getRideId())
                .addLineItem(
                        SessionCreateParams.LineItem.builder()
                                .setQuantity(1L)
                                .setPriceData(
                                        SessionCreateParams.LineItem.PriceData.builder()
                                                .setCurrency(request.getCurrency().name().toLowerCase())
                                                .setUnitAmount(ride.getFare().longValue())
                                                .setProductData(
                                                        SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                .setName("RIDE_PAYMENT_" + request.getRideId())
                                                                .build()
                                                )
                                                .build()
                                )
                                .build()
                )
                .putMetadata("rideId", String.valueOf(request.getRideId()))
                .putMetadata("userId", String.valueOf(userId))
                .build();

        Session session = Session.create(params);

        log.info("Stripe session created: sessionId={}, rideId={}, userId={}",
                session.getId(), request.getRideId(), userId);

        return session;
    }

    @Transactional(rollbackFor = Exception.class)
    public void persistPayment(PaymentRequestDto request, RideResponseDto ride, Long userId, String stripeSessionId) {

        // DB-level idempotency (still required even if checked earlier)
        if (paymentRepository.existsByRideId(request.getRideId())) {
            log.warn("Duplicate payment attempt detected for rideId={}, userId={}",
                    request.getRideId(), userId);

            throw new InvalidPaymentException(
                    "Payment already initiated for this ride",
                    HttpStatus.CONFLICT,
                    "DUPLICATE_PAYMENT"
            );
        }

        Payment payment = Payment.builder()
                .rideId(request.getRideId())
                .userId(userId)
                .amount(ride.getFare().longValue())
                .method(request.getMethod())
                .currency(request.getCurrency())
                .status(PaymentStatus.PENDING)
                .stripeSessionId(stripeSessionId)
                .timestamp(LocalDateTime.now())
                .build();

        Payment savedPayment = paymentRepository.save(payment);

        log.info("Payment record persisted: paymentId={}, rideId={}, userId={}",
                savedPayment.getPaymentId(), request.getRideId(), userId);

    }

    @Override
    public PaymentResponseDto verifyPaymentByPolling(Long rideId, Long userId) throws StripeException {

        log.info("Verifying payment by polling for rideId={}, userId={}", rideId, userId);

        // 1. Read-only fetch (fast, no transaction)
        Payment payment = paymentRepository
                .findTopByRideIdAndUserIdOrderByTimestampDesc(rideId, userId)
                .orElseThrow(() -> new InvalidPaymentException(
                        "Payment record not found for this ride",
                        HttpStatus.NOT_FOUND,
                        "PAYMENT_NOT_FOUND"
                ));

        // 2. Terminal state short-circuit
        if (payment.getStatus() == PaymentStatus.PAID) {
            return toResponse(payment);
        }

        // 3. External Stripe call (NO transaction)
        Session session = stripeSessionFetcher.fetch(payment.getStripeSessionId());

        // 4. Transactional DB update
        Payment updatedPayment = updatePaymentFromStripe(
                payment.getPaymentId(),
                session.getStatus(),
                session.getPaymentStatus()
        );

        return toResponse(updatedPayment);
    }

    @Transactional(rollbackFor = Exception.class)
    public Payment updatePaymentFromStripe(String paymentId, String stripeSessionStatus, String stripePaymentStatus) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment not found"));

        if ("complete".equals(stripeSessionStatus)
                && "paid".equals(stripePaymentStatus)) {

            payment.setStatus(PaymentStatus.PAID);
            log.info("Payment marked PAID for paymentId={}", paymentId);

        } else if ("expired".equals(stripeSessionStatus)) {

            payment.setStatus(PaymentStatus.FAILED);
            log.warn("Payment marked FAILED for paymentId={}", paymentId);
        }

        // save() not strictly required, but explicit is fine
        return paymentRepository.save(payment);
    }

    @Override
    public PaymentResponseDto getReceiptByRideId(Long rideId, Long userId) {

        log.info("Fetching payment receipt for rideId={}, userId={}", rideId, userId);

        Payment payment = paymentRepository
                .findTopByRideIdAndUserIdOrderByTimestampDesc(rideId, userId)
                .orElseThrow(() -> {
                    log.warn("Receipt not found for rideId={}, userId={}", rideId, userId);
                    return new InvalidPaymentException(
                            "Payment receipt not found",
                            HttpStatus.NOT_FOUND, "RECEIPT_NOT_FOUND");
                });

        if (payment.getStatus() != PaymentStatus.PAID) {
            log.warn("Receipt unavailable — status={} for rideId={}, userId={}", payment.getStatus(), rideId, userId);
            throw new InvalidPaymentException(
                    "Receipt is not available. Payment status is: " + payment.getStatus(),
                    HttpStatus.UNPROCESSABLE_ENTITY, "RECEIPT_NOT_AVAILABLE");
        }

        log.info("Receipt fetched for rideId={}, userId={}", rideId, userId);
        return toResponse(payment);
    }

    @Override
    public PaymentResponseDto getPaymentStatus(Long rideId, Long userId) {

        log.info("Fetching payment status for rideId={}, userId={}", rideId, userId);

        Payment payment = paymentRepository
                .findTopByRideIdAndUserIdOrderByTimestampDesc(rideId, userId)
                .orElseThrow(() -> {
                    log.warn("Payment record not found for rideId={}, userId={}", rideId, userId);
                    return new InvalidPaymentException(
                            "Payment record not found",
                            HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND");
                });

        log.info("Payment status={} for rideId={}, userId={}", payment.getStatus(), rideId, userId);
        return toResponse(payment);
    }

    @Override
    @Transactional
    public StripeCheckoutResponseDto retryPayment(Long rideId, Long userId) throws StripeException {

        log.info("Retrying payment for rideId={}, userId={}", rideId, userId);

        // 1. Fetch the latest payment record
        Payment lastPayment = paymentRepository
                .findTopByRideIdAndUserIdOrderByTimestampDesc(rideId, userId)
                .orElseThrow(() -> {
                    log.warn("No previous payment found for rideId={}, userId={}", rideId, userId);
                    return new InvalidPaymentException(
                            "No previous payment found for this ride",
                            HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND");
                });

        log.debug("Last payment status={} for rideId={}, userId={}", lastPayment.getStatus(), rideId, userId);

        // 2. Validate retry eligibility
        if (lastPayment.getStatus() == PaymentStatus.PAID) {
            throw new InvalidPaymentException(
                    "Payment already completed for this ride",
                    HttpStatus.CONFLICT, "PAYMENT_ALREADY_PAID");
        }

        if (lastPayment.getStatus() == PaymentStatus.REFUNDED) {
            throw new InvalidPaymentException(
                    "Refunded payments cannot be retried",
                    HttpStatus.UNPROCESSABLE_ENTITY, "PAYMENT_REFUNDED");
        }

        // 3. If PENDING — check if the existing Stripe session is still usable
        if (lastPayment.getStatus() == PaymentStatus.PENDING) {
            Session existingSession = stripeSessionFetcher.fetch(lastPayment.getStripeSessionId());
            if (!"expired".equals(existingSession.getStatus())) {
                log.info("Existing Stripe session still active for rideId={} — returning existing URL", rideId);
                return new StripeCheckoutResponseDto(existingSession.getId(), existingSession.getUrl());
            }
        }

        // 4. Create new Stripe session for retry
        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendUrl + "/customer/rides/verify-payment/" + rideId)
                .setCancelUrl(frontendUrl + "/public/cancel/" + rideId)
                .addLineItem(
                        SessionCreateParams.LineItem.builder()
                                .setQuantity(1L)
                                .setPriceData(
                                        SessionCreateParams.LineItem.PriceData.builder()
                                                .setCurrency(lastPayment.getCurrency().name().toLowerCase())
                                                .setUnitAmount(lastPayment.getAmount())
                                                .setProductData(
                                                        SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                .setName("RIDE_PAYMENT_RETRY_" + rideId)
                                                                .build()
                                                )
                                                .build()
                                )
                                .build()
                )
                .putMetadata("rideId", String.valueOf(rideId))
                .putMetadata("userId", String.valueOf(userId))
                .build();

        Session session = Session.create(params);

        // 5. Persist new payment record for the retry attempt
        Payment retryPayment = Payment.builder()
                .paymentId(UUID.randomUUID().toString())
                .rideId(rideId)
                .userId(userId)
                .amount(lastPayment.getAmount())
                .currency(lastPayment.getCurrency())
                .method(lastPayment.getMethod())
                .stripeSessionId(session.getId())
                .status(PaymentStatus.PENDING)
                .timestamp(LocalDateTime.now())
                .build();

        paymentRepository.save(retryPayment);
        log.info("Retry payment created: paymentId={}, rideId={}, userId={}, sessionId={}",
                retryPayment.getPaymentId(), rideId, userId, session.getId());

        return new StripeCheckoutResponseDto(session.getId(), session.getUrl());
    }

    private PaymentResponseDto toResponse(Payment payment) {
        return PaymentResponseDto.builder()
                .paymentId(payment.getPaymentId())
                .rideId(payment.getRideId())
                .userId(payment.getUserId())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .method(payment.getMethod())
                .status(payment.getStatus())
                .timestamp(payment.getTimestamp())
                .build();
    }
}
