package com.stylesphere.dto;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Paged review listing for a product along with aggregate rating summary.
 */
public record ProductReviewsResponse(
        List<ReviewResponse> items,
        int page,
        int totalPages,
        long totalItems,
        BigDecimal averageRating,
        long reviewCount
) {
    public static ProductReviewsResponse from(
            Page<ReviewResponse> reviewPage,
            BigDecimal averageRating,
            long reviewCount) {
        return new ProductReviewsResponse(
                reviewPage.getContent(),
                reviewPage.getNumber(),
                reviewPage.getTotalPages(),
                reviewPage.getTotalElements(),
                averageRating,
                reviewCount
        );
    }
}
