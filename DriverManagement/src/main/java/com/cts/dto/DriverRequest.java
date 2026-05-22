package com.cts.dto;

import com.cts.entity.Vehicle;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DriverRequest {

    @NotBlank(message = "License number is required")
    @Pattern(regexp = "^[A-Z]{2}[0-9]{2}\\s[0-9]{4}\\s[0-9]{4}$",
            message = "Invalid license number format. Example: TN01 2024 1234")
    private String licenseNumber;

    @NotNull(message = "Vehicle details are required")
    @Valid
    private Vehicle vehicle;
}