package com.cts.controller;

import com.cts.dto.PromoValidateRequest;
import com.cts.dto.PromoValidateResponse;
import com.cts.entity.PromoCode;
import com.cts.service.PromoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/promo")
@Tag(name = "Promo Codes", description = "APIs for promo code management and validation")
public class PromoController {

    private final PromoService promoService;

    public PromoController(PromoService promoService) {
        this.promoService = promoService;
    }

    @Operation(summary = "Validate a promo code")
    @PostMapping("/validate")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<PromoValidateResponse> validate(
            @RequestBody PromoValidateRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(promoService.validate(request.getCode(), request.getFare(), userId));
    }

    @Operation(summary = "Get all promo codes (Admin)")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PromoCode>> getAll() {
        return ResponseEntity.ok(promoService.getAllPromoCodes());
    }

    @Operation(summary = "Create a promo code (Admin)")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PromoCode> create(@RequestBody PromoCode promo) {
        return ResponseEntity.ok(promoService.createPromoCode(promo));
    }

    @Operation(summary = "Toggle active/inactive (Admin)")
    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PromoCode> toggle(@PathVariable String id) {
        return ResponseEntity.ok(promoService.togglePromoCode(id));
    }

    @Operation(summary = "Delete a promo code (Admin)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        promoService.deletePromoCode(id);
        return ResponseEntity.noContent().build();
    }
}