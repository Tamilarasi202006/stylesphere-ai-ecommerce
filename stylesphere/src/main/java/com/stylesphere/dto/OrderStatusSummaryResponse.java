package com.stylesphere.dto;

/**
 * Order counts grouped by OrderStatus (0 when none exist for a status).
 */
public record OrderStatusSummaryResponse(
        long placed,
        long confirmed,
        long shipped,
        long delivered,
        long cancelled
) {}
