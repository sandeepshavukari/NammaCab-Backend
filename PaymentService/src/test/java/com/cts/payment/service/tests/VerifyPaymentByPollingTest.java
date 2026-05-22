package com.cts.payment.service.tests;

import com.cts.payment.dto.response.PaymentResponseDto;
import com.cts.payment.enums.PaymentStatus;
import com.cts.payment.exception.InvalidPaymentException;
import com.cts.payment.model.Payment;
import com.cts.payment.repository.PaymentRepository;
import com.cts.payment.service.impl.PaymentServiceImpl;
import com.cts.payment.stripe.StripeSessionFetcher;
import com.stripe.exception.ApiConnectionException;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentServiceImpl - verifyPaymentByPolling() Tests")
public class VerifyPaymentByPollingTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private StripeSessionFetcher stripeSessionFetcher;

    @Mock
    private Session stripeSession;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private Payment pendingPayment;

    private static final Long   RIDE_ID        = 1L;
    private static final Long   USER_ID        = 456L;
    private static final String PAYMENT_ID     = "PAY-001";
    private static final String STRIPE_SESSION = "ss_test_abc123";

    @BeforeEach
    void setUp() {
        pendingPayment = new Payment();
        pendingPayment.setPaymentId(PAYMENT_ID);
        pendingPayment.setRideId(RIDE_ID);
        pendingPayment.setUserId(USER_ID);
        pendingPayment.setAmount(5000L);
        pendingPayment.setStatus(PaymentStatus.PENDING);
        pendingPayment.setStripeSessionId(STRIPE_SESSION);
        pendingPayment.setTimestamp(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should mark payment PAID when Stripe returns complete + paid")
    void shouldMarkPaid_whenStripeComplete() throws Exception {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));
        when(stripeSessionFetcher.fetch(STRIPE_SESSION)).thenReturn(stripeSession);
        when(stripeSession.getStatus()).thenReturn("complete");
        when(stripeSession.getPaymentStatus()).thenReturn("paid");
        // updatePaymentFromStripe() calls findById then save
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.save(pendingPayment)).thenReturn(pendingPayment);

        PaymentResponseDto response = paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID);

        assertThat(response.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(paymentRepository, times(1)).save(pendingPayment);
    }

    @Test
    @DisplayName("Should NOT update status when Stripe session is not complete, but save is still called")
    void shouldNotUpdateStatus_whenStripeIncomplete() throws Exception {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));
        when(stripeSessionFetcher.fetch(STRIPE_SESSION)).thenReturn(stripeSession);
        when(stripeSession.getStatus()).thenReturn("open");
        when(stripeSession.getPaymentStatus()).thenReturn("unpaid");
        // updatePaymentFromStripe() always calls findById then save
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.save(pendingPayment)).thenReturn(pendingPayment);

        PaymentResponseDto response = paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID);

        assertThat(response.getStatus()).isEqualTo(PaymentStatus.PENDING);
        verify(paymentRepository, times(1)).save(pendingPayment);
    }

    @Test
    @DisplayName("Should NOT poll Stripe or save again when payment is already PAID")
    void shouldNotSaveAgain_whenAlreadyPaid() throws Exception {
        pendingPayment.setStatus(PaymentStatus.PAID);

        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));

        PaymentResponseDto response = paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID);

        assertThat(response.getStatus()).isEqualTo(PaymentStatus.PAID);
        // Terminal state: Stripe is never polled and nothing is saved
        verifyNoInteractions(stripeSessionFetcher);
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw InvalidPaymentException when payment not found in DB")
    void shouldThrow_whenPaymentNotFound() {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("Payment record not found for this ride");

        verifyNoInteractions(stripeSessionFetcher);
    }

    @Test
    @DisplayName("Should propagate StripeException when Stripe fetch fails")
    void shouldPropagateStripeException_whenStripeFails() throws Exception {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));
        when(stripeSessionFetcher.fetch(STRIPE_SESSION))
                .thenThrow(new ApiConnectionException("Stripe unreachable", null));

        assertThatThrownBy(() -> paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID))
                .isInstanceOf(ApiConnectionException.class)
                .hasMessageContaining("Stripe unreachable");

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should return correctly mapped PaymentResponseDto")
    void shouldReturnMappedResponse() throws Exception {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));
        when(stripeSessionFetcher.fetch(STRIPE_SESSION)).thenReturn(stripeSession);
        when(stripeSession.getStatus()).thenReturn("open");
        when(stripeSession.getPaymentStatus()).thenReturn("unpaid");
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.save(pendingPayment)).thenReturn(pendingPayment);

        PaymentResponseDto response = paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID);

        assertThat(response.getPaymentId()).isEqualTo(PAYMENT_ID);
        assertThat(response.getRideId()).isEqualTo(RIDE_ID);
        assertThat(response.getUserId()).isEqualTo(USER_ID);
        assertThat(response.getAmount()).isEqualTo(5000L);
        assertThat(response.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    @DisplayName("Should mark payment FAILED when Stripe session is expired")
    void shouldMarkFailed_whenStripeSessionExpired() throws Exception {
        when(paymentRepository.findTopByRideIdAndUserIdOrderByTimestampDesc(RIDE_ID, USER_ID))
                .thenReturn(Optional.of(pendingPayment));
        when(stripeSessionFetcher.fetch(STRIPE_SESSION)).thenReturn(stripeSession);
        when(stripeSession.getStatus()).thenReturn("expired");
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.save(pendingPayment)).thenReturn(pendingPayment);

        PaymentResponseDto response = paymentService.verifyPaymentByPolling(RIDE_ID, USER_ID);

        assertThat(response.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(paymentRepository, times(1)).save(pendingPayment);
    }
}
