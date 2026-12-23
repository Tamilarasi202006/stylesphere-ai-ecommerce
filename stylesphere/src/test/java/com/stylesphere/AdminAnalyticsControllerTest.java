package com.stylesphere;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.AdminAnalyticsController;
import com.stylesphere.dto.AnalyticsSummaryResponse;
import com.stylesphere.dto.MonthlyRevenueResponse;
import com.stylesphere.dto.OrderStatusSummaryResponse;
import com.stylesphere.dto.TopCategoryResponse;
import com.stylesphere.dto.TopProductResponse;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.AnalyticsService;
import java.math.BigDecimal;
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
 * MockMvc tests for /api/admin/analytics verifying 401 without token,
 * 403 for CUSTOMER, 200 JSON shapes for ADMIN, and 400 for invalid limit.
 */
@WebMvcTest(controllers = AdminAnalyticsController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminAnalyticsControllerTest {

    private static final List<String> ALL_ENDPOINTS = List.of(
            "/api/admin/analytics/summary",
            "/api/admin/analytics/revenue/monthly",
            "/api/admin/analytics/products/top",
            "/api/admin/analytics/categories/top",
            "/api/admin/analytics/orders/status-summary"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AnalyticsService analyticsService;

    @MockitoBean
    private UserRepository userRepository;

    private String adminToken;
    private String customerToken;

    @BeforeEach
    void setUp() {
        User admin = new User();
        admin.setId(1L);
        admin.setName("Admin");
        admin.setEmail("admin@example.com");
        admin.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        admin.setRole(Role.ADMIN);

        User customer = new User();
        customer.setId(2L);
        customer.setName("Alice");
        customer.setEmail("alice@example.com");
        customer.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        customer.setRole(Role.CUSTOMER);

        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(customer));
        adminToken = jwtService.generateToken(admin);
        customerToken = jwtService.generateToken(customer);
    }

    @Test
    void allAnalyticsEndpointsReturn401WithoutToken() throws Exception {
        for (String endpoint : ALL_ENDPOINTS) {
            mockMvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void allAnalyticsEndpointsReturn403ForCustomer() throws Exception {
        for (String endpoint : ALL_ENDPOINTS) {
            mockMvc.perform(get(endpoint)
                            .header("Authorization", "Bearer " + customerToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
    }

    @Test
    void adminGets200WithExpectedJsonShapesAndInvalidLimitReturns400() throws Exception {
        when(analyticsService.getSummary())
                .thenReturn(new AnalyticsSummaryResponse(10L, new BigDecimal("1250.00"), 5L, 20L));
        when(analyticsService.getMonthlyRevenue())
                .thenReturn(List.of(new MonthlyRevenueResponse(2026, 12, 4L, new BigDecimal("500.00"))));
        when(analyticsService.getTopProducts(10))
                .thenReturn(List.of(new TopProductResponse(10L, "Silk Dress", 3L, new BigDecimal("300.00"))));
        when(analyticsService.getTopCategories(10))
                .thenReturn(List.of(new TopCategoryResponse(2L, "Dresses", 6L, new BigDecimal("600.00"))));
        when(analyticsService.getOrderStatusSummary())
                .thenReturn(new OrderStatusSummaryResponse(2L, 3L, 1L, 3L, 1L));
        when(analyticsService.getTopProducts(0))
                .thenThrow(new IllegalArgumentException("limit must be between 1 and 50"));

        mockMvc.perform(get("/api/admin/analytics/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(10))
                .andExpect(jsonPath("$.totalRevenue").value(1250.00))
                .andExpect(jsonPath("$.totalCustomers").value(5))
                .andExpect(jsonPath("$.totalProducts").value(20));

        mockMvc.perform(get("/api/admin/analytics/revenue/monthly")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].year").value(2026))
                .andExpect(jsonPath("$[0].month").value(12))
                .andExpect(jsonPath("$[0].orderCount").value(4))
                .andExpect(jsonPath("$[0].revenue").value(500.00));

        mockMvc.perform(get("/api/admin/analytics/products/top")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(10))
                .andExpect(jsonPath("$[0].productName").value("Silk Dress"))
                .andExpect(jsonPath("$[0].quantitySold").value(3))
                .andExpect(jsonPath("$[0].revenue").value(300.00));

        mockMvc.perform(get("/api/admin/analytics/categories/top")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").value(2))
                .andExpect(jsonPath("$[0].categoryName").value("Dresses"))
                .andExpect(jsonPath("$[0].quantitySold").value(6))
                .andExpect(jsonPath("$[0].revenue").value(600.00));

        mockMvc.perform(get("/api/admin/analytics/orders/status-summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placed").value(2))
                .andExpect(jsonPath("$.confirmed").value(3))
                .andExpect(jsonPath("$.shipped").value(1))
                .andExpect(jsonPath("$.delivered").value(3))
                .andExpect(jsonPath("$.cancelled").value(1));

        mockMvc.perform(get("/api/admin/analytics/products/top")
                        .param("limit", "0")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
