package com.stylesphere.dto;

import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.OrderStatusHistory;
import java.time.LocalDateTime;

/**
 * Single status transition item returned in order tracking responses.
 */
public record OrderStatusHistoryResponse(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        LocalDateTime changedAt,
        String note
) {
    public static OrderStatusHistoryResponse from(OrderStatusHistory entry) {
        return new OrderStatusHistoryResponse(
                entry.getFromStatus(),
                entry.getToStatus(),
                entry.getCreatedAt(),
                entry.getNote()
        );
    }
}
