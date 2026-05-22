package com.cts.payment.dto.response;

import com.cts.payment.enums.Currency;
import com.cts.payment.enums.PaymentMethod;
import com.cts.payment.enums.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentResponseDto {

    private String paymentId;
    private Long rideId;
    private Long userId;
    private Long amount;
    private Currency currency;
    private PaymentMethod method;
    private PaymentStatus status;
    private LocalDateTime timestamp;
}
