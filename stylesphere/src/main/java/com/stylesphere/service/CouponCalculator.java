package com.stylesphere.service;

import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import com.stylesphere.exception.ConflictException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Stateless helper for normalizing coupon codes, checking eligibility rules,
 * and calculating BigDecimal discounts without allowing negative order totals.
 */
@Component
public class CouponCalculator {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    /** Trims and uppercases a coupon code; returns null if blank or null. */
    public String normalizeCode(String code) {
        if (code == null) {
            return null;
        }
        String trimmed = code.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    /** Validates active flag, expiry timestamp, usage limit, and minimum order amount. */
    public void validateEligibility(Coupon coupon, BigDecimal orderAmount, LocalDateTime now) {
        if (!coupon.isActive()) {
            throw new ConflictException("Coupon '" + coupon.getCode() + "' is inactive");
        }
        if (coupon.getExpiresAt() != null && coupon.getExpiresAt().isBefore(now)) {
            throw new ConflictException("Coupon '" + coupon.getCode() + "' has expired");
        }
        int used = coupon.getUsedCount() != null ? coupon.getUsedCount() : 0;
        if (coupon.getUsageLimit() != null && used >= coupon.getUsageLimit()) {
            throw new ConflictException("Coupon '" + coupon.getCode() + "' has reached its usage limit");
        }
        if (coupon.getMinOrderAmount() != null && orderAmount.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new ConflictException(
                    "Order amount must be at least " + coupon.getMinOrderAmount()
                            + " to use coupon '" + coupon.getCode() + "'");
        }
    }

    /** Computes the discount amount capped by maxDiscountAmount and orderAmount. */
    public BigDecimal calculateDiscount(Coupon coupon, BigDecimal orderAmount) {
        BigDecimal safeOrderAmount = orderAmount.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount;

        if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
            discount = safeOrderAmount
                    .multiply(coupon.getDiscountValue())
                    .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        } else {
            discount = coupon.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
        }

        if (coupon.getMaxDiscountAmount() != null
                && discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
            discount = coupon.getMaxDiscountAmount().setScale(2, RoundingMode.HALF_UP);
        }

        // Clamp so order total can never become negative
        if (discount.compareTo(safeOrderAmount) > 0) {
            discount = safeOrderAmount;
        }
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return discount;
    }

    /** Returns max(0.00, orderAmount - discountAmount) rounded to 2 decimal places. */
    public BigDecimal calculateFinalAmount(BigDecimal orderAmount, BigDecimal discountAmount) {
        return orderAmount.subtract(discountAmount)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
