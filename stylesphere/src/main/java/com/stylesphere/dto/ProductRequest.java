package com.stylesphere.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal discount,
        @NotNull @PositiveOrZero Integer stock,
        @NotBlank @Size(max = 80) String brand,
        @Size(max = 40) String color,
        @Size(max = 20) String size,
        @Size(max = 500) String imageUrl,
        @NotNull Long categoryId) { }
