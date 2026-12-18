package com.stylesphere.dto;

import com.stylesphere.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Admin request payload for PUT /api/admin/orders/{id}/status.
 */
public record UpdateOrderStatusRequest(

        @NotNull(message = "Order status is required.")
        OrderStatus status
) {
}
