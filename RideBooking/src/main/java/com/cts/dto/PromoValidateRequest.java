package com.cts.dto;

import lombok.Data;

@Data
public class PromoValidateRequest {
    private String code;
    private Long fare;   // in rupees (matches frontend fareEstimate)
}