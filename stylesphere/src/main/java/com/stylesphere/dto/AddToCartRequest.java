package com.stylesphere.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for POST /api/cart/items.
 * User identity is always taken from the JWT, never from the request body.
 */
public record AddToCartRequest(

        @NotNull(message = "Product ID is required.")
        Long productId,

        @NotNull(message = "Quantity is required.")
        @Min(value = 1, message = "Quantity must be between 1 and 10.")
        @Max(value = 10, message = "Quantity must be between 1 and 10.")
        Integer quantity
) {
}
