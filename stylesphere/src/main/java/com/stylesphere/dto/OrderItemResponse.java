package com.stylesphere.dto;

import com.stylesphere.entity.OrderItem;
import java.math.BigDecimal;

/**
 * Line item snapshot inside an OrderResponse.
 */
public record OrderItemResponse(
        Long productId,
        String productName,
        BigDecimal unitPrice,
        BigDecimal discount,
        Integer quantity,
        BigDecimal lineTotal
) {
    /** Maps an OrderItem entity to its response DTO. */
    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getProduct().getId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getDiscount(),
                item.getQuantity(),
                item.getLineTotal()
        );
    }
}
