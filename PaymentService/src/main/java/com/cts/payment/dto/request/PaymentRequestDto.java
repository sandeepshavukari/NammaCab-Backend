package com.cts.payment.dto.request;

import com.cts.payment.enums.Currency;
import com.cts.payment.enums.PaymentMethod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRequestDto {

    @NotNull(message = "RideId must not be blank")
    private Long rideId;

    @NotNull(message = "PaymentMethod must not be null")
    private PaymentMethod method;

    @NotNull(message = "Currency must not be null")
    private Currency currency;
}
