package com.cts.service;

import com.cts.dto.PromoValidateResponse;
import com.cts.entity.DiscountType;
import com.cts.entity.PromoCode;
import com.cts.entity.RideStatus;
import com.cts.repository.PromoCodeRepository;
import com.cts.repository.RideRepository;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
public class PromoService {

    private final PromoCodeRepository promoCodeRepository;
    private final RideRepository rideRepository;

    public PromoService(PromoCodeRepository promoCodeRepository,
                        RideRepository rideRepository) {
        this.promoCodeRepository = promoCodeRepository;
        this.rideRepository = rideRepository;
    }

    // ── Called by frontend "Apply" button (read-only, no usedCount change) ──────
    public PromoValidateResponse validate(String code, Long fareRupees, Long userId) {
        return check(code, fareRupees, userId, false);
    }

    // ── Called during actual booking (validates + increments usedCount) ──────────
    @Transactional
    public PromoValidateResponse applyPromo(String code, Long fareRupees, Long userId) {
        return check(code, fareRupees, userId, true);
    }

    // ── Admin CRUD ───────────────────────────────────────────────────────────────
    public List<PromoCode> getAllPromoCodes() {
        return promoCodeRepository.findAll();
    }

    @Transactional
    public PromoCode createPromoCode(PromoCode promo) {
        promo.setCode(promo.getCode().toUpperCase().trim());
        promo.setUsedCount(0);
        return promoCodeRepository.save(promo);
    }

    @Transactional
    public PromoCode togglePromoCode(String id) {
        PromoCode promo = promoCodeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Promo code not found"));
        promo.setActive(!promo.isActive());
        return promoCodeRepository.save(promo);
    }

    @Transactional
    public void deletePromoCode(String id) {
        promoCodeRepository.deleteById(id);
    }

    // ── Core validation logic ────────────────────────────────────────────────────
    private PromoValidateResponse check(String code, Long fareRupees, Long userId, boolean apply) {
        PromoCode promo = promoCodeRepository.findByCodeIgnoreCase(code).orElse(null);

        if (promo == null)        return invalid("Invalid promo code");
        if (!promo.isActive())    return invalid("This promo code is not active");

        LocalDate today = LocalDate.now();
        if (today.isBefore(promo.getValidFrom()) || today.isAfter(promo.getValidTo()))
            return invalid("This promo code has expired");

        if (promo.getUsageLimit() != null && promo.getUsedCount() >= promo.getUsageLimit())
            return invalid("This promo code has reached its usage limit");

        if (fareRupees < promo.getMinRideFare())
            return invalid("Minimum fare of ₹" + promo.getMinRideFare() + " required for this code");

        if (promo.isFirstRideOnly()) {
            long completedRides = rideRepository.countByUserIdAndStatus(userId, RideStatus.COMPLETED);
            if (completedRides > 0)
                return invalid("This code is only valid for your first ride");
        }

        // Calculate discount
        long discount;
        if (promo.getDiscountType() == DiscountType.PERCENTAGE) {
            discount = Math.round(fareRupees * promo.getDiscountValue() / 100.0);
            if (promo.getMaxDiscount() != null)
                discount = Math.min(discount, promo.getMaxDiscount());
        } else {
            discount = promo.getDiscountValue().longValue();
        }
        discount = Math.min(discount, fareRupees); // can't exceed fare
        long finalFare = fareRupees - discount;

        if (apply) {
            promo.setUsedCount(promo.getUsedCount() + 1);
            promoCodeRepository.save(promo);
            log.info("Promo code '{}' applied by userId={}, usedCount now {}", code, userId, promo.getUsedCount());
        }

        return PromoValidateResponse.builder()
                .valid(true)
                .code(promo.getCode())
                .discountAmount(discount)
                .finalFare(finalFare)
                .discountType(promo.getDiscountType().name())
                .discountValue(promo.getDiscountValue())
                .message("Promo applied! You save ₹" + discount)
                .build();
    }

    private PromoValidateResponse invalid(String msg) {
        return PromoValidateResponse.builder()
                .valid(false)
                .message(msg)
                .discountAmount(0L)
                .finalFare(0L)
                .build();
    }
}