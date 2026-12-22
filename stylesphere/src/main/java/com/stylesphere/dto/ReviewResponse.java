package com.stylesphere.dto;

import com.stylesphere.entity.Review;
import java.time.LocalDateTime;

/**
 * API representation of a single product review.
 */
public record ReviewResponse(
        Long id,
        Long productId,
        Long userId,
        String userName,
        Integer rating,
        String title,
        String comment,
        LocalDateTime createdAt
) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                review.getUser().getId(),
                review.getUser().getName(),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
