package com.stylesphere.dto;

import com.stylesphere.entity.DiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Admin request payload for creating or updating a coupon.
 */
public record CouponRequest(
        @NotBlank(message = "Coupon code is required")
        @Size(max = 50, message = "Coupon code must be at most 50 characters")
        String code,

        @NotNull(message = "Discount type is required")
        DiscountType discountType,

        @NotNull(message = "Discount value is required")
        @DecimalMin(value = "0.01", message = "Discount value must be greater than 0")
        BigDecimal discountValue,

        @DecimalMin(value = "0.00", message = "Minimum order amount must be >= 0")
        BigDecimal minOrderAmount,

        @DecimalMin(value = "0.01", message = "Maximum discount amount must be > 0")
        BigDecimal maxDiscountAmount,

        @Min(value = 1, message = "Usage limit must be at least 1")
        Integer usageLimit,

        Boolean active,

        LocalDateTime expiresAt
) {}
