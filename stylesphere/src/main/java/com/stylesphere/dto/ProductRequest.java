package com.stylesphere.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * DTO used when creating or updating a product.
 */
public record ProductRequest(

        @NotBlank(message = "Product name is required.")
        @Size(min = 2, max = 150, message = "Product name must be between 2 and 150 characters.")
        String name,

        @Size(max = 1000, message = "Description cannot exceed 1000 characters.")
        String description,

        @NotNull(message = "Price is required.")
        @Positive(message = "Price must be greater than zero.")
        @Digits(integer = 8, fraction = 2, message = "Price must have up to 8 digits and 2 decimal places.")
        BigDecimal price,

        @NotNull(message = "Discount is required.")
        @DecimalMin(value = "0", message = "Discount cannot be negative.")
        @DecimalMax(value = "100", message = "Discount cannot be greater than 100.")
        @Digits(integer = 3, fraction = 2, message = "Discount must have up to 3 digits and 2 decimal places.")
        BigDecimal discount,

        @NotNull(message = "Stock quantity is required.")
        @PositiveOrZero(message = "Stock cannot be negative.")
        Integer stock,

        @NotBlank(message = "Brand is required.")
        @Size(max = 80, message = "Brand name cannot exceed 80 characters.")
        String brand,

        @Size(max = 40, message = "Color cannot exceed 40 characters.")
        String color,

        @Size(max = 20, message = "Size cannot exceed 20 characters.")
        String size,

        @Size(max = 500, message = "Image URL cannot exceed 500 characters.")
        @Pattern(
                regexp = "^(https?://\\S+)?$",
                message = "Image URL must be a valid HTTP or HTTPS URL."
        )
        String imageUrl,

        @NotNull(message = "Category ID is required.")
        Long categoryId

) {
}