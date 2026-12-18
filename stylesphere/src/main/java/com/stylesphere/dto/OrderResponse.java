package com.stylesphere.dto;

import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Order details returned to customers and admins.
 */
public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal totalAmount,
        String shippingAddress,
        PaymentMethod paymentMethod,
        LocalDateTime createdAt,
        List<OrderItemResponse> items
) {
    /** Maps an Order entity and its items to an OrderResponse DTO. */
    public static OrderResponse from(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getShippingAddress(),
                order.getPaymentMethod(),
                order.getCreatedAt(),
                itemResponses
        );
    }
}
