package com.stylesphere.service.impl;

import com.stylesphere.dto.ProductReviewsResponse;
import com.stylesphere.dto.ReviewRequest;
import com.stylesphere.dto.ReviewResponse;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Review;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.ReviewRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.ReviewService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements product review retrieval, verified-purchase creation,
 * and owner-only update/delete operations.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    @Override
    public ProductReviewsResponse getProductReviews(Long productId, int page, int size) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", productId);
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<ReviewResponse> reviewPage = reviewRepository
                .findByProductIdOrderByCreatedAtDescIdDesc(productId, pageable)
                .map(ReviewResponse::from);

        Double rawAverage = reviewRepository.findAverageRatingByProductId(productId);
        BigDecimal averageRating = BigDecimal.valueOf(rawAverage != null ? rawAverage : 0.0)
                .setScale(2, RoundingMode.HALF_UP);
        long reviewCount = reviewRepository.countByProductId(productId);

        return ProductReviewsResponse.from(reviewPage, averageRating, reviewCount);
    }

    @Override
    @Transactional
    public ReviewResponse createReview(String userEmail, Long productId, ReviewRequest request) {
        User user = getUser(userEmail);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

        boolean hasDeliveredOrder = orderRepository.existsByUserIdAndProductIdAndStatus(
                user.getId(), productId, OrderStatus.DELIVERED);
        if (!hasDeliveredOrder) {
            throw new ConflictException(
                    "You can only review products that you have received in a DELIVERED order");
        }

        if (reviewRepository.existsByUserIdAndProductId(user.getId(), productId)) {
            throw new ConflictException("You have already reviewed this product");
        }

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(request.rating());
        review.setTitle(request.title().trim());
        review.setComment(normalizeComment(request.comment()));

        Review saved = reviewRepository.saveAndFlush(review);
        return ReviewResponse.from(saved);
    }

    @Override
    @Transactional
    public ReviewResponse updateReview(String userEmail, Long reviewId, ReviewRequest request) {
        User user = getUser(userEmail);
        // Scoping by userId returns 404 when the review does not exist or belongs to someone else
        Review review = reviewRepository.findByIdAndUserId(reviewId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));

        review.setRating(request.rating());
        review.setTitle(request.title().trim());
        review.setComment(normalizeComment(request.comment()));

        Review saved = reviewRepository.saveAndFlush(review);
        return ReviewResponse.from(saved);
    }

    @Override
    @Transactional
    public void deleteReview(String userEmail, Long reviewId) {
        User user = getUser(userEmail);
        // Scoping by userId returns 404 when the review does not exist or belongs to someone else
        Review review = reviewRepository.findByIdAndUserId(reviewId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));

        reviewRepository.delete(review);
    }

    private String normalizeComment(String comment) {
        if (comment == null) {
            return null;
        }
        String trimmed = comment.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
