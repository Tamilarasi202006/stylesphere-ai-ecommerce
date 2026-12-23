package com.stylesphere.dto;

import java.math.BigDecimal;

/**
 * Monthly revenue aggregate for non-cancelled orders, returned oldest month first.
 */
public record MonthlyRevenueResponse(
        Integer year,
        Integer month,
        Long orderCount,
        BigDecimal revenue
) {}
