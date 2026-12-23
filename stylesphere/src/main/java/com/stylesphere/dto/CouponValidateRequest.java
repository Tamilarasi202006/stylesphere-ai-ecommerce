package com.stylesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for POST /api/coupons/validate.
 * Subtotal is always computed server-side from the caller's cart, never sent by the client.
 */
public record CouponValidateRequest(
        @NotBlank(message = "Coupon code is required")
        @Size(max = 50, message = "Coupon code must be at most 50 characters")
        String code
) {}
