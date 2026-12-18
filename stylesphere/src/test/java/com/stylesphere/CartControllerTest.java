package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

import com.stylesphere.controller.CartController;
import com.stylesphere.dto.AddToCartRequest;
import com.stylesphere.dto.CartItemResponse;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.UpdateCartItemRequest;
import com.stylesphere.entity.CartItem;
import com.stylesphere.entity.Product;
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
import com.stylesphere.service.CartService;
import java.math.BigDecimal;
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
 * MockMvc tests for CartController with a mocked CartService.
 * Verifies JWT-authenticated user resolution, validation, BigDecimal totals,
 * and ApiError responses for 401, 400, 404, and 409.
 */
@WebMvcTest(controllers = CartController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CartService cartService;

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
    void cartEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/api/cart"));
    }

    @Test
    void getCartReturnsItemsAndTotalsForJwtUser() throws Exception {
        CartResponse response = new CartResponse(
                List.of(new CartItemResponse(
                        10L,
                        "Linen Blazer",
                        new BigDecimal("100.00"),
                        new BigDecimal("10.00"),
                        2,
                        new BigDecimal("180.00"))),
                2,
                new BigDecimal("180.00"));

        when(cartService.getCart("alice@example.com")).thenReturn(response);

        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(2))
                .andExpect(jsonPath("$.cartTotal").value(180.00))
                .andExpect(jsonPath("$.items[0].productId").value(10))
                .andExpect(jsonPath("$.items[0].productName").value("Linen Blazer"))
                .andExpect(jsonPath("$.items[0].price").value(100.00))
                .andExpect(jsonPath("$.items[0].discount").value(10.00))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].lineTotal").value(180.00));

        verify(cartService).getCart("alice@example.com");
    }

    @Test
    void addItemValidatesQuantityAndReturnsCreatedCart() throws Exception {
        AddToCartRequest request = new AddToCartRequest(10L, 2);
        CartResponse response = new CartResponse(
                List.of(new CartItemResponse(
                        10L,
                        "Linen Blazer",
                        new BigDecimal("100.00"),
                        new BigDecimal("10.00"),
                        2,
                        new BigDecimal("180.00"))),
                2,
                new BigDecimal("180.00"));

        when(cartService.addItem(eq("alice@example.com"), eq(request))).thenReturn(response);

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": 10,
                                  "quantity": 2
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cartTotal").value(180.00));

        // Quantity outside 1..10 triggers 400 ApiError
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": 10,
                                  "quantity": 11
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void addItemReturns409OnInsufficientStockAnd404WhenProductMissing() throws Exception {
        when(cartService.addItem(eq("alice@example.com"), eq(new AddToCartRequest(10L, 5))))
                .thenThrow(new ConflictException("Insufficient stock for product 'Linen Blazer'. Available: 2"));

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": 10,
                                  "quantity": 5
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));

        when(cartService.addItem(eq("alice@example.com"), eq(new AddToCartRequest(999L, 1))))
                .thenThrow(new ResourceNotFoundException("Product", 999L));

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": 999,
                                  "quantity": 1
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void updateItemUpdatesQuantityAndValidatesRange() throws Exception {
        UpdateCartItemRequest request = new UpdateCartItemRequest(4);
        CartResponse response = new CartResponse(
                List.of(new CartItemResponse(
                        10L,
                        "Linen Blazer",
                        new BigDecimal("50.00"),
                        BigDecimal.ZERO,
                        4,
                        new BigDecimal("200.00"))),
                4,
                new BigDecimal("200.00"));

        when(cartService.updateItem(eq("alice@example.com"), eq(10L), eq(request))).thenReturn(response);

        mockMvc.perform(put("/api/cart/items/10")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(4))
                .andExpect(jsonPath("$.cartTotal").value(200.00));

        mockMvc.perform(put("/api/cart/items/10")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deleteItemAndClearCartReturnNoContentOrNotFound() throws Exception {
        mockMvc.perform(delete("/api/cart/items/10")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNoContent());

        verify(cartService).removeItem("alice@example.com", 10L);

        doThrow(new ResourceNotFoundException("Cart item not found for product id 999"))
                .when(cartService).removeItem("alice@example.com", 999L);

        mockMvc.perform(delete("/api/cart/items/999")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/cart")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNoContent());

        verify(cartService).clearCart("alice@example.com");
    }

    @Test
    void cartResponseComputesDiscountedBigDecimalLineAndCartTotals() {
        Product blazer = new Product();
        blazer.setId(1L);
        blazer.setName("Linen Blazer");
        blazer.setPrice(new BigDecimal("100.00"));
        blazer.setDiscount(new BigDecimal("15.00"));

        Product tee = new Product();
        tee.setId(2L);
        tee.setName("Cotton Tee");
        tee.setPrice(new BigDecimal("25.50"));
        tee.setDiscount(BigDecimal.ZERO);

        CartItem item1 = new CartItem();
        item1.setProduct(blazer);
        item1.setQuantity(2);

        CartItem item2 = new CartItem();
        item2.setProduct(tee);
        item2.setQuantity(3);

        CartResponse cart = CartResponse.from(List.of(item1, item2));

        assertEquals(new BigDecimal("170.00"), cart.items().get(0).lineTotal());
        assertEquals(new BigDecimal("76.50"), cart.items().get(1).lineTotal());
        assertEquals(new BigDecimal("246.50"), cart.cartTotal());
        assertEquals(5, cart.itemCount());
    }
}
