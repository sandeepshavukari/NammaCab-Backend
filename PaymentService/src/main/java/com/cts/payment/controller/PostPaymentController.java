package com.cts.payment.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/public")
@Tag(name = "Post Payment Controller", description = "Endpoints for handling post-payment actions")
public class PostPaymentController {

    @Operation(summary = "Handle successful payment", description = "Endpoint to handle actions after a successful payment")
    @GetMapping("/success/{rideId}")
    public String success(@PathVariable String rideId) {
        return "Payment Successful for rideId: " + rideId;
    }

    @Operation(summary = "Handle cancelled payment", description = "Endpoint to handle actions after a cancelled payment")
    @GetMapping("/cancel/{rideId}")
    public String cancel(@PathVariable String rideId) {
        return "Payment Cancelled for rideId: " + rideId;
    }
}
