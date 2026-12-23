package com.stylesphere.dto;

import java.math.BigDecimal;

/**
 * Top-selling category aggregate for non-cancelled orders.
 */
public record TopCategoryResponse(
        Long categoryId,
        String categoryName,
        Long quantitySold,
        BigDecimal revenue
) {}
