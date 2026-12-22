package com.stylesphere;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.ReviewController;
import com.stylesphere.dto.ProductReviewsResponse;
import com.stylesphere.dto.ReviewRequest;
import com.stylesphere.dto.ReviewResponse;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.ReviewService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * MockMvc tests for ReviewController covering public paged reads,
 * auth enforcement, validation, conflict rules, and owner-only PUT/DELETE.
 */
@WebMvcTest(controllers = ReviewController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ReviewService reviewService;

    @MockitoBean
    private UserRepository userRepository;

    private String customerToken;

    @BeforeEach
    void setUp() {
        User customer = new User();
        customer.setId(1L);
        customer.setName("Alice");
        customer.setEmail("alice@example.com");
        customer.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        customer.setRole(Role.CUSTOMER);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(customer));
        customerToken = jwtService.generateToken(customer);
    }

    @Test
    void getProductReviewsIsPublicAndReturnsSummary() throws Exception {
        ReviewResponse item = new ReviewResponse(
                100L,
                10L,
                1L,
                "Alice",
                5,
                "Amazing quality",
                "Soft fabric and great fit.",
                LocalDateTime.of(2026, 12, 22, 10, 30));

        ProductReviewsResponse response = new ProductReviewsResponse(
                List.of(item),
                0,
                1,
                1,
                new BigDecimal("4.50"),
                2L);

        when(reviewService.getProductReviews(10L, 0, 10)).thenReturn(response);

        mockMvc.perform(get("/api/products/10/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(4.50))
                .andExpect(jsonPath("$.reviewCount").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(100))
                .andExpect(jsonPath("$.items[0].rating").value(5))
                .andExpect(jsonPath("$.items[0].title").value("Amazing quality"));

        verify(reviewService).getProductReviews(10L, 0, 10);
    }

    @Test
    void writeEndpointsRequireAuthentication() throws Exception {
        String body = """
                {
                  "rating": 5,
                  "title": "Great"
                }
                """;

        mockMvc.perform(post("/api/products/10/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(put("/api/reviews/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(delete("/api/reviews/100"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createReviewAllowsCustomerWithOptionalCommentAndReturns201() throws Exception {
        ReviewResponse response = new ReviewResponse(
                100L,
                10L,
                1L,
                "Alice",
                4,
                "Nice fit",
                null,
                LocalDateTime.of(2026, 12, 22, 11, 0));

        when(reviewService.createReview(eq("alice@example.com"), eq(10L), any(ReviewRequest.class)))
                .thenReturn(response);

        String body = """
                {
                  "rating": 4,
                  "title": "Nice fit"
                }
                """;

        mockMvc.perform(post("/api/products/10/reviews")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.productId").value(10))
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.title").value("Nice fit"));

        verify(reviewService).createReview(eq("alice@example.com"), eq(10L), any(ReviewRequest.class));
    }

    @Test
    void createReviewReturns400OnInvalidRatingOrBlankTitle() throws Exception {
        String invalidBody = """
                {
                  "rating": 6,
                  "title": "   "
                }
                """;

        mockMvc.perform(post("/api/products/10/reviews")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createReviewReturns409ForDuplicateOrUndeliveredOrder() throws Exception {
        when(reviewService.createReview(eq("alice@example.com"), eq(10L), any(ReviewRequest.class)))
                .thenThrow(new ConflictException("You have already reviewed this product"));

        String body = """
                {
                  "rating": 5,
                  "title": "Loved it"
                }
                """;

        mockMvc.perform(post("/api/products/10/reviews")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("You have already reviewed this product"));

        when(reviewService.createReview(eq("alice@example.com"), eq(11L), any(ReviewRequest.class)))
                .thenThrow(new ConflictException("You can only review products that you have received in a DELIVERED order"));

        mockMvc.perform(post("/api/products/11/reviews")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("You can only review products that you have received in a DELIVERED order"));
    }

    @Test
    void updateReviewReturns200ForOwnerAnd404ForOtherUser() throws Exception {
        ReviewResponse updated = new ReviewResponse(
                100L,
                10L,
                1L,
                "Alice",
                5,
                "Updated title",
                "Updated comment",
                LocalDateTime.of(2026, 12, 22, 11, 0));

        when(reviewService.updateReview(eq("alice@example.com"), eq(100L), any(ReviewRequest.class)))
                .thenReturn(updated);

        String body = """
                {
                  "rating": 5,
                  "title": "Updated title",
                  "comment": "Updated comment"
                }
                """;

        mockMvc.perform(put("/api/reviews/100")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.comment").value("Updated comment"));

        when(reviewService.updateReview(eq("alice@example.com"), eq(200L), any(ReviewRequest.class)))
                .thenThrow(new ResourceNotFoundException("Review", 200L));

        mockMvc.perform(put("/api/reviews/200")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deleteReviewReturns204ForOwnerAnd404ForOtherUser() throws Exception {
        mockMvc.perform(delete("/api/reviews/100")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNoContent());

        verify(reviewService).deleteReview("alice@example.com", 100L);

        doThrow(new ResourceNotFoundException("Review", 200L))
                .when(reviewService).deleteReview("alice@example.com", 200L);

        mockMvc.perform(delete("/api/reviews/200")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
