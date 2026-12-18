package com.stylesphere.dto;

import com.stylesphere.entity.CartItem;
import com.stylesphere.entity.Product;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Single line item in the shopping cart response.
 * Uses BigDecimal for price, discount percentage, and lineTotal.
 */
public record CartItemResponse(
        Long productId,
        String productName,
        BigDecimal price,
        BigDecimal discount,
        Integer quantity,
        BigDecimal lineTotal
) {
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    /** Maps a CartItem entity to its DTO and computes lineTotal after discount. */
    public static CartItemResponse from(CartItem item) {
        Product product = item.getProduct();
        BigDecimal price = product.getPrice();
        BigDecimal discount = product.getDiscount() != null ? product.getDiscount() : BigDecimal.ZERO;

        // Effective unit price percentage = (100 - discount) / 100
        BigDecimal effectivePercent = ONE_HUNDRED.subtract(discount);
        BigDecimal lineTotal = price
                .multiply(effectivePercent)
                .multiply(BigDecimal.valueOf(item.getQuantity()))
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

        return new CartItemResponse(
                product.getId(),
                product.getName(),
                price,
                discount,
                item.getQuantity(),
                lineTotal
        );
    }
}
