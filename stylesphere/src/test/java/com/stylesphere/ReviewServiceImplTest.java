package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stylesphere.dto.ProductReviewsResponse;
import com.stylesphere.dto.ReviewRequest;
import com.stylesphere.dto.ReviewResponse;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Review;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.ReviewRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.impl.ReviewServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for ReviewServiceImpl verifying delivered-order eligibility,
 * duplicate prevention, owner-only edit/delete, optional comment normalization,
 * and average rating calculation.
 */
@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private User alice;
    private Product jacket;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setName("Alice");
        alice.setEmail("alice@example.com");
        alice.setRole(Role.CUSTOMER);

        jacket = new Product();
        jacket.setId(10L);
        jacket.setName("Denim Jacket");
    }

    @Test
    void createReviewSucceedsForDeliveredOrderAndNormalizesBlankComment() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(productRepository.findById(10L)).thenReturn(Optional.of(jacket));
        when(orderRepository.existsByUserIdAndProductIdAndStatus(1L, 10L, OrderStatus.DELIVERED))
                .thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(1L, 10L)).thenReturn(false);
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId(100L);
            r.setCreatedAt(LocalDateTime.of(2026, 12, 23, 13, 0));
            return r;
        });

        ReviewResponse response = reviewService.createReview(
                "alice@example.com", 10L, new ReviewRequest(5, "  Great fit  ", "   "));

        assertEquals(100L, response.id());
        assertEquals(10L, response.productId());
        assertEquals(1L, response.userId());
        assertEquals(5, response.rating());
        assertEquals("Great fit", response.title());
        assertNull(response.comment());
    }

    @Test
    void createReviewThrowsConflictWhenOrderNotDelivered() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(productRepository.findById(10L)).thenReturn(Optional.of(jacket));
        when(orderRepository.existsByUserIdAndProductIdAndStatus(1L, 10L, OrderStatus.DELIVERED))
                .thenReturn(false);

        assertThrows(ConflictException.class, () ->
                reviewService.createReview("alice@example.com", 10L, new ReviewRequest(5, "Great", null)));
    }

    @Test
    void createReviewThrowsConflictOnDuplicateReview() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(productRepository.findById(10L)).thenReturn(Optional.of(jacket));
        when(orderRepository.existsByUserIdAndProductIdAndStatus(1L, 10L, OrderStatus.DELIVERED))
                .thenReturn(true);
        when(reviewRepository.existsByUserIdAndProductId(1L, 10L)).thenReturn(true);

        assertThrows(ConflictException.class, () ->
                reviewService.createReview("alice@example.com", 10L, new ReviewRequest(4, "Nice", "Again")));
    }

    @Test
    void updateReviewUpdatesOwnReviewAndThrows404ForOtherUsersReview() {
        Review existing = new Review();
        existing.setId(100L);
        existing.setUser(alice);
        existing.setProduct(jacket);
        existing.setRating(4);
        existing.setTitle("Old title");
        existing.setComment("Old comment");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(reviewRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(existing));
        when(reviewRepository.saveAndFlush(existing)).thenReturn(existing);

        ReviewResponse updated = reviewService.updateReview(
                "alice@example.com", 100L, new ReviewRequest(5, "  New title  ", "  New comment  "));

        assertEquals(5, updated.rating());
        assertEquals("New title", updated.title());
        assertEquals("New comment", updated.comment());

        when(reviewRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () ->
                reviewService.updateReview("alice@example.com", 999L, new ReviewRequest(3, "Nope", null)));
    }

    @Test
    void deleteReviewDeletesOwnReviewAndThrows404ForOtherUsersReview() {
        Review existing = new Review();
        existing.setId(100L);
        existing.setUser(alice);
        existing.setProduct(jacket);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(reviewRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(existing));

        reviewService.deleteReview("alice@example.com", 100L);
        verify(reviewRepository).delete(existing);

        when(reviewRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () ->
                reviewService.deleteReview("alice@example.com", 999L));
    }

    @Test
    void getProductReviewsCalculatesAverageRatingRoundedHalfUp() {
        Review r = new Review();
        r.setId(100L);
        r.setUser(alice);
        r.setProduct(jacket);
        r.setRating(5);
        r.setTitle("Awesome");
        r.setCreatedAt(LocalDateTime.of(2026, 12, 23, 12, 0));

        when(productRepository.existsById(10L)).thenReturn(true);
        when(reviewRepository.findByProductIdOrderByCreatedAtDescIdDesc(any(Long.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(r)));
        when(reviewRepository.findAverageRatingByProductId(10L)).thenReturn(4.333333333);
        when(reviewRepository.countByProductId(10L)).thenReturn(3L);

        ProductReviewsResponse response = reviewService.getProductReviews(10L, 0, 10);

        assertEquals(new BigDecimal("4.33"), response.averageRating());
        assertEquals(3L, response.reviewCount());
        assertEquals(1, response.items().size());
    }

    @Test
    void getProductReviewsReturnsZeroAverageWhenNoReviews() {
        when(productRepository.existsById(10L)).thenReturn(true);
        when(reviewRepository.findByProductIdOrderByCreatedAtDescIdDesc(any(Long.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(reviewRepository.findAverageRatingByProductId(10L)).thenReturn(0.0);
        when(reviewRepository.countByProductId(10L)).thenReturn(0L);

        ProductReviewsResponse response = reviewService.getProductReviews(10L, 0, 10);

        assertEquals(new BigDecimal("0.00"), response.averageRating());
        assertEquals(0L, response.reviewCount());
        assertEquals(0, response.items().size());
    }
}
