package com.stylesphere.dto;

import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Admin API representation of a Coupon.
 */
public record CouponResponse(
        Long id,
        String code,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minOrderAmount,
        BigDecimal maxDiscountAmount,
        Integer usageLimit,
        Integer usedCount,
        boolean active,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {
    public static CouponResponse from(Coupon coupon) {
        return new CouponResponse(
                coupon.getId(),
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinOrderAmount(),
                coupon.getMaxDiscountAmount(),
                coupon.getUsageLimit(),
                coupon.getUsedCount(),
                coupon.isActive(),
                coupon.getExpiresAt(),
                coupon.getCreatedAt()
        );
    }
}
