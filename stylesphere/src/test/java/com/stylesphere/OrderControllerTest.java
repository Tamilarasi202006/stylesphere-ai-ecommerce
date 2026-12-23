package com.stylesphere;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.AdminOrderController;
import com.stylesphere.controller.OrderController;
import com.stylesphere.dto.OrderItemResponse;
import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.OrderStatusHistoryResponse;
import com.stylesphere.dto.OrderTrackingResponse;
import com.stylesphere.dto.PlaceOrderRequest;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.PaymentMethod;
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
import com.stylesphere.service.OrderService;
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
 * MockMvc tests for OrderController and AdminOrderController with mocked OrderService.
 */
@WebMvcTest(controllers = {OrderController.class, AdminOrderController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserRepository userRepository;

    private String customerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        User customer = new User();
        customer.setId(1L);
        customer.setName("Alice");
        customer.setEmail("alice@example.com");
        customer.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        customer.setRole(Role.CUSTOMER);

        User admin = new User();
        admin.setId(2L);
        admin.setName("Bob");
        admin.setEmail("admin@example.com");
        admin.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        admin.setRole(Role.ADMIN);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(customer));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        customerToken = jwtService.generateToken(customer);
        adminToken = jwtService.generateToken(admin);
    }

    @Test
    void orderAndAdminEndpointsRequireToken() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/admin/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void placeOrderReturns201AndHandlesValidationOrEmptyCartConflict() throws Exception {
        OrderResponse placed = sampleOrder(100L, OrderStatus.PLACED);
        PlaceOrderRequest request = new PlaceOrderRequest("221B Baker Street, London", PaymentMethod.COD);
        when(orderService.placeOrder(eq("alice@example.com"), eq(request))).thenReturn(placed);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shippingAddress": "221B Baker Street, London",
                                  "paymentMethod": "COD"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.paymentMethod").value("COD"))
                .andExpect(jsonPath("$.totalAmount").value(180.00));

        // Validation error -> 400 ApiError
        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shippingAddress": "123",
                                  "paymentMethod": null
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Empty cart -> 409 ApiError
        when(orderService.placeOrder(eq("alice@example.com"), eq(request)))
                .thenThrow(new ConflictException("Cannot place an order with an empty cart"));

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shippingAddress": "221B Baker Street, London",
                                  "paymentMethod": "COD"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void getMyOrdersAndGetByIdAndCancelWorkAndEnforceErrors() throws Exception {
        when(orderService.getMyOrders("alice@example.com"))
                .thenReturn(List.of(sampleOrder(100L, OrderStatus.PLACED)));

        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100));

        when(orderService.getMyOrder("alice@example.com", 100L))
                .thenReturn(sampleOrder(100L, OrderStatus.PLACED));

        mockMvc.perform(get("/api/orders/100")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));

        when(orderService.getMyOrder("alice@example.com", 999L))
                .thenThrow(new ResourceNotFoundException("Order", 999L));

        mockMvc.perform(get("/api/orders/999")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        when(orderService.cancelOrder("alice@example.com", 100L))
                .thenReturn(sampleOrder(100L, OrderStatus.CANCELLED));

        mockMvc.perform(post("/api/orders/100/cancel")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        when(orderService.cancelOrder("alice@example.com", 101L))
                .thenThrow(new ConflictException("Only PLACED or CONFIRMED orders can be cancelled"));

        mockMvc.perform(post("/api/orders/101/cancel")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void adminOrderEndpointsRequireAdminRoleAndReturn403ForCustomer() throws Exception {
        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/admin/orders/100/status")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "SHIPPED"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        when(orderService.getAllOrders()).thenReturn(List.of(sampleOrder(100L, OrderStatus.PLACED)));

        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100));

        when(orderService.updateOrderStatus(100L, OrderStatus.SHIPPED, "admin@example.com"))
                .thenReturn(sampleOrder(100L, OrderStatus.SHIPPED));

        mockMvc.perform(put("/api/admin/orders/100/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "SHIPPED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));

        verify(orderService).updateOrderStatus(100L, OrderStatus.SHIPPED, "admin@example.com");
    }

    @Test
    void trackingEndpointEnforcesAuthAndOwnership() throws Exception {
        // 401 without token
        mockMvc.perform(get("/api/orders/100/tracking"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 404 for another user's order
        when(orderService.getOrderTracking("alice@example.com", 999L, false))
                .thenThrow(new ResourceNotFoundException("Order", 999L));

        mockMvc.perform(get("/api/orders/999/tracking")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 200 for owner
        OrderTrackingResponse tracking = new OrderTrackingResponse(
                100L,
                OrderStatus.SHIPPED,
                List.of(new OrderStatusHistoryResponse(
                        OrderStatus.CONFIRMED,
                        OrderStatus.SHIPPED,
                        LocalDateTime.of(2026, 12, 23, 14, 0),
                        "Updated by admin")));
        when(orderService.getOrderTracking("alice@example.com", 100L, false)).thenReturn(tracking);

        mockMvc.perform(get("/api/orders/100/tracking")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100))
                .andExpect(jsonPath("$.currentStatus").value("SHIPPED"))
                .andExpect(jsonPath("$.history[0].fromStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.history[0].toStatus").value("SHIPPED"))
                .andExpect(jsonPath("$.history[0].note").value("Updated by admin"));
    }

    private OrderResponse sampleOrder(Long id, OrderStatus status) {
        return new OrderResponse(
                id,
                status,
                new BigDecimal("180.00"),
                new BigDecimal("0.00"),
                null,
                new BigDecimal("180.00"),
                "221B Baker Street, London",
                PaymentMethod.COD,
                null,
                LocalDateTime.of(2026, 12, 18, 18, 30),
                List.of(new OrderItemResponse(
                        10L,
                        "Linen Blazer",
                        new BigDecimal("100.00"),
                        new BigDecimal("10.00"),
                        2,
                        new BigDecimal("180.00"))));
    }
}
