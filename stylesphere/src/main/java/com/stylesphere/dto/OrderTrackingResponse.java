package com.stylesphere.dto;

import com.stylesphere.entity.OrderStatus;
import java.util.List;

/**
 * Tracking response returned by GET /api/orders/{id}/tracking.
 */
public record OrderTrackingResponse(
        Long orderId,
        OrderStatus currentStatus,
        List<OrderStatusHistoryResponse> history
) {}
