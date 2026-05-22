package com.cts.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromoValidateResponse {
    private boolean valid;
    private Long discountAmount;   // rupees
    private Long finalFare;        // rupees
    private String message;
    private String code;
    private String discountType;
    private Double discountValue;
}