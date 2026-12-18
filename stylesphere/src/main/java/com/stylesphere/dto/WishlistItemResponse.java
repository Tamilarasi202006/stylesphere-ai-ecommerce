package com.stylesphere.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.WishlistItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Wishlist item returned to the client.
 * Includes product pricing, computed finalPrice with BigDecimal, optional imageUrl, and addedAt.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WishlistItemResponse(
        Long productId,
        String name,
        BigDecimal price,
        BigDecimal discount,
        BigDecimal finalPrice,
        String imageUrl,
        LocalDateTime addedAt
) {
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    /** Maps a WishlistItem entity to its response DTO and computes finalPrice after discount. */
    public static WishlistItemResponse from(WishlistItem item) {
        Product product = item.getProduct();
        BigDecimal price = product.getPrice();
        BigDecimal discount = product.getDiscount() != null ? product.getDiscount() : BigDecimal.ZERO;

        BigDecimal effectivePercent = ONE_HUNDRED.subtract(discount);
        BigDecimal finalPrice = price
                .multiply(effectivePercent)
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

        return new WishlistItemResponse(
                product.getId(),
                product.getName(),
                price,
                discount,
                finalPrice,
                product.getImageUrl(),
                item.getCreatedAt()
        );
    }
}
