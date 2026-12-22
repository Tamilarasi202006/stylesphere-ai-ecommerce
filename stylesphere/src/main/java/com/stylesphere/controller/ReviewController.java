package com.stylesphere.controller;

import com.stylesphere.dto.ProductReviewsResponse;
import com.stylesphere.dto.ReviewRequest;
import com.stylesphere.dto.ReviewResponse;
import com.stylesphere.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes public product review reads and authenticated customer review writes.
 * Author identity is always resolved from the JWT Authentication principal.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /** GET /api/products/{productId}/reviews -> public paged reviews newest-first with rating summary. */
    @GetMapping("/products/{productId}/reviews")
    public ProductReviewsResponse getProductReviews(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviewService.getProductReviews(productId, page, size);
    }

    /** POST /api/products/{productId}/reviews -> creates a review for a delivered product (201 Created). */
    @PostMapping("/products/{productId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse createReview(
            Authentication authentication,
            @PathVariable Long productId,
            @Valid @RequestBody ReviewRequest request) {
        return reviewService.createReview(authentication.getName(), productId, request);
    }

    /** PUT /api/reviews/{reviewId} -> updates the logged-in user's own review (404 otherwise). */
    @PutMapping("/reviews/{reviewId}")
    public ReviewResponse updateReview(
            Authentication authentication,
            @PathVariable Long reviewId,
            @Valid @RequestBody ReviewRequest request) {
        return reviewService.updateReview(authentication.getName(), reviewId, request);
    }

    /** DELETE /api/reviews/{reviewId} -> deletes the logged-in user's own review (204 No Content, 404 otherwise). */
    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(Authentication authentication, @PathVariable Long reviewId) {
        reviewService.deleteReview(authentication.getName(), reviewId);
    }
}
