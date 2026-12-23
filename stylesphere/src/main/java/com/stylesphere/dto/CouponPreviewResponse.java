package com.stylesphere.dto;

import com.stylesphere.entity.DiscountType;
import java.math.BigDecimal;

/**
 * Preview result showing the calculated discount and final payable amount for a valid coupon.
 */
public record CouponPreviewResponse(
        String code,
        DiscountType discountType,
        BigDecimal originalAmount,
        BigDecimal discountAmount,
        BigDecimal finalAmount
) {}
