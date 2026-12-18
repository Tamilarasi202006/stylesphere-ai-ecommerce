package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.WishlistController;
import com.stylesphere.dto.CartItemResponse;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.WishlistItemResponse;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.entity.WishlistItem;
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
import com.stylesphere.service.WishlistService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * MockMvc tests for WishlistController with a mocked WishlistService.
 * Covers 401 without token, add 201, duplicate 409, list 200, remove 204, and move-to-cart.
 */
@WebMvcTest(controllers = WishlistController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class WishlistControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private WishlistService wishlistService;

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
    void wishlistEndpointsRequireTokenAndReturn401ApiError() throws Exception {
        mockMvc.perform(get("/api/wishlist"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/wishlist"));

        mockMvc.perform(post("/api/wishlist/10/move-to-cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/wishlist/10/move-to-cart"));
    }

    @Test
    void addItemReturns201Created() throws Exception {
        LocalDateTime addedAt = LocalDateTime.of(2026, 12, 18, 18, 0);
        WishlistItemResponse response = new WishlistItemResponse(
                10L,
                "Silk Scarf",
                new BigDecimal("80.00"),
                new BigDecimal("25.00"),
                new BigDecimal("60.00"),
                "https://cdn.example.com/scarf.jpg",
                addedAt);

        when(wishlistService.addItem("alice@example.com", 10L)).thenReturn(response);

        mockMvc.perform(post("/api/wishlist/10")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(10))
                .andExpect(jsonPath("$.name").value("Silk Scarf"))
                .andExpect(jsonPath("$.price").value(80.00))
                .andExpect(jsonPath("$.discount").value(25.00))
                .andExpect(jsonPath("$.finalPrice").value(60.00))
                .andExpect(jsonPath("$.imageUrl").value("https://cdn.example.com/scarf.jpg"))
                .andExpect(jsonPath("$.addedAt").isNotEmpty());

        verify(wishlistService).addItem("alice@example.com", 10L);
    }

    @Test
    void addDuplicateItemReturns409AndMissingProductReturns404() throws Exception {
        when(wishlistService.addItem("alice@example.com", 10L))
                .thenThrow(new ConflictException("Product is already in your wishlist"));

        mockMvc.perform(post("/api/wishlist/10")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Product is already in your wishlist"));

        when(wishlistService.addItem("alice@example.com", 999L))
                .thenThrow(new ResourceNotFoundException("Product", 999L));

        mockMvc.perform(post("/api/wishlist/999")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void getWishlistReturnsItemsAndOmitsNullImageUrl() throws Exception {
        LocalDateTime addedAt = LocalDateTime.of(2026, 12, 18, 18, 0);
        WishlistItemResponse item = new WishlistItemResponse(
                10L,
                "Silk Scarf",
                new BigDecimal("80.00"),
                new BigDecimal("25.00"),
                new BigDecimal("60.00"),
                null,
                addedAt);

        when(wishlistService.getWishlist("alice@example.com")).thenReturn(List.of(item));

        mockMvc.perform(get("/api/wishlist")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(10))
                .andExpect(jsonPath("$[0].name").value("Silk Scarf"))
                .andExpect(jsonPath("$[0].finalPrice").value(60.00))
                .andExpect(jsonPath("$[0].imageUrl").doesNotExist());

        verify(wishlistService).getWishlist("alice@example.com");
    }

    @Test
    void removeItemReturns204And404WhenMissing() throws Exception {
        mockMvc.perform(delete("/api/wishlist/10")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNoContent());

        verify(wishlistService).removeItem("alice@example.com", 10L);

        doThrow(new ResourceNotFoundException("Wishlist item not found for product id 999"))
                .when(wishlistService).removeItem("alice@example.com", 999L);

        mockMvc.perform(delete("/api/wishlist/999")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void moveToCartReturnsCartResponseAnd409OnStockFailure() throws Exception {
        CartResponse cartResponse = new CartResponse(
                List.of(new CartItemResponse(
                        10L,
                        "Silk Scarf",
                        new BigDecimal("80.00"),
                        new BigDecimal("25.00"),
                        1,
                        new BigDecimal("60.00"))),
                1,
                new BigDecimal("60.00"));

        when(wishlistService.moveToCart("alice@example.com", 10L)).thenReturn(cartResponse);

        mockMvc.perform(post("/api/wishlist/10/move-to-cart")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(1))
                .andExpect(jsonPath("$.cartTotal").value(60.00))
                .andExpect(jsonPath("$.items[0].productId").value(10))
                .andExpect(jsonPath("$.items[0].lineTotal").value(60.00));

        verify(wishlistService).moveToCart("alice@example.com", 10L);

        when(wishlistService.moveToCart("alice@example.com", 11L))
                .thenThrow(new ConflictException("Insufficient stock for product 'Out of Stock'. Available: 0"));

        mockMvc.perform(post("/api/wishlist/11/move-to-cart")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void wishlistItemResponseComputesBigDecimalFinalPrice() {
        Product p = new Product();
        p.setId(5L);
        p.setName("Wool Coat");
        p.setPrice(new BigDecimal("200.00"));
        p.setDiscount(new BigDecimal("12.50"));
        p.setImageUrl(null);

        WishlistItem item = new WishlistItem();
        item.setProduct(p);
        item.setCreatedAt(LocalDateTime.of(2026, 12, 18, 18, 5));

        WishlistItemResponse dto = WishlistItemResponse.from(item);
        assertEquals(new BigDecimal("175.00"), dto.finalPrice());
        assertNull(dto.imageUrl());
    }
}
