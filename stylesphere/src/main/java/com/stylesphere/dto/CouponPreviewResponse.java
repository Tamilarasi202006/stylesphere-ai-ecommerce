package com.stylesphere.dto;

import java.math.BigDecimal;

/**
 * Read-only preview result for POST /api/coupons/validate using the caller's server-side cart subtotal.
 */
public record CouponPreviewResponse(
        String code,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal totalAfterDiscount,
        boolean valid,
        String message
) {}
