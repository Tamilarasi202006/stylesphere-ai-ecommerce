package com.stylesphere.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request body for PATCH /api/admin/coupons/{id}/active.
 */
public record CouponActiveRequest(
        @NotNull(message = "active flag is required")
        Boolean active
) {}
