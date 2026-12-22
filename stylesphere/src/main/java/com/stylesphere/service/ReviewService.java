package com.stylesphere.service;

import com.stylesphere.dto.ProductReviewsResponse;
import com.stylesphere.dto.ReviewRequest;
import com.stylesphere.dto.ReviewResponse;

/**
 * Business operations for product reviews and ratings.
 */
public interface ReviewService {

    ProductReviewsResponse getProductReviews(Long productId, int page, int size);

    ReviewResponse createReview(String userEmail, Long productId, ReviewRequest request);

    ReviewResponse updateReview(String userEmail, Long reviewId, ReviewRequest request);

    void deleteReview(String userEmail, Long reviewId);
}
