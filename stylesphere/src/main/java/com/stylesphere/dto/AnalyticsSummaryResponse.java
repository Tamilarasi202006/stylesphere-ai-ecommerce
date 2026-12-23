package com.stylesphere.dto;

import java.math.BigDecimal;

/**
 * High-level store metrics returned by GET /api/admin/analytics/summary.
 */
public record AnalyticsSummaryResponse(
        long totalOrders,
        BigDecimal totalRevenue,
        long totalCustomers,
        long totalProducts
) {}
