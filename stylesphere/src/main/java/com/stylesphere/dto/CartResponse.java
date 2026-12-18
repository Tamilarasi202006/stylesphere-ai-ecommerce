package com.stylesphere.dto;

import com.stylesphere.entity.CartItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Full shopping cart response containing line items, total item count, and cartTotal.
 */
public record CartResponse(
        List<CartItemResponse> items,
        int itemCount,
        BigDecimal cartTotal
) {
    /** Builds a CartResponse by mapping each item and summing line totals with BigDecimal. */
    public static CartResponse from(List<CartItem> cartItems) {
        List<CartItemResponse> itemResponses = cartItems.stream()
                .map(CartItemResponse::from)
                .toList();

        int itemCount = itemResponses.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();

        BigDecimal cartTotal = itemResponses.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new CartResponse(itemResponses, itemCount, cartTotal);
    }
}
