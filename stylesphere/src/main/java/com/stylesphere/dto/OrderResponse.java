package com.stylesphere.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.PaymentMethod;
import com.stylesphere.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Order details returned to customers and admins.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        String couponCode,
        BigDecimal totalAmount,
        String shippingAddress,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        LocalDateTime createdAt,
        List<OrderItemResponse> items
) {
    /** Maps an Order entity and its items without a payment status. */
    public static OrderResponse from(Order order) {
        return from(order, null);
    }

    /** Maps an Order entity, its items, and its latest PaymentStatus to an OrderResponse DTO. */
    public static OrderResponse from(Order order, PaymentStatus paymentStatus) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getCouponCode(),
                order.getTotalAmount(),
                order.getShippingAddress(),
                order.getPaymentMethod(),
                paymentStatus,
                order.getCreatedAt(),
                itemResponses
        );
    }
}
