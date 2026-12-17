package com.stylesphere.dto;

import com.stylesphere.entity.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(Long id, String name, String description, BigDecimal price, BigDecimal discount,
        Integer stock, String brand, String color, String size, String imageUrl,
        Long categoryId, String categoryName, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getPrice(), p.getDiscount(),
                p.getStock(), p.getBrand(), p.getColor(), p.getSize(), p.getImageUrl(),
                p.getCategory().getId(), p.getCategory().getName(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
