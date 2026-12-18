package com.stylesphere.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for PUT /api/cart/items/{productId}.
 */
public record UpdateCartItemRequest(

        @NotNull(message = "Quantity is required.")
        @Min(value = 1, message = "Quantity must be between 1 and 10.")
        @Max(value = 10, message = "Quantity must be between 1 and 10.")
        Integer quantity
) {
}
