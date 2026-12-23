package com.stylesphere.dto;

import java.math.BigDecimal;

/**
 * Top-selling product aggregate for non-cancelled orders.
 */
public record TopProductResponse(
        Long productId,
        String productName,
        Long quantitySold,
        BigDecimal revenue
) {}
