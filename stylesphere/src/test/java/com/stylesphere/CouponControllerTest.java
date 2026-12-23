package com.stylesphere;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.CouponController;
import com.stylesphere.dto.CouponPreviewResponse;
import com.stylesphere.dto.CouponValidateRequest;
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
import com.stylesphere.service.CouponService;
import java.math.BigDecimal;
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
 * MockMvc tests for POST /api/coupons/validate verifying server-side cart preview shape
 * and that the authenticated caller is forwarded to CouponService.
 */
@WebMvcTest(controllers = CouponController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class CouponControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CouponService couponService;

    @MockitoBean
    private UserRepository userRepository;

    private String customerToken;

    @BeforeEach
    void setUp() {
        User customer = new User();
        customer.setId(2L);
        customer.setName("Alice");
        customer.setEmail("alice@example.com");
        customer.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        customer.setRole(Role.CUSTOMER);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(customer));
        customerToken = jwtService.generateToken(customer);
    }

    @Test
    void validateUsesCallerCartAndIgnoresClientAmount() throws Exception {
        CouponPreviewResponse preview = new CouponPreviewResponse(
                "SAVE20",
                new BigDecimal("200.00"),
                new BigDecimal("40.00"),
                new BigDecimal("160.00"),
                true,
                "Coupon applied successfully");

        when(couponService.validateCoupon(eq("alice@example.com"), any(CouponValidateRequest.class)))
                .thenReturn(preview);

        // Even if a client sends orderAmount in JSON, it is ignored and subtotal comes from the server cart
        mockMvc.perform(post("/api/coupons/validate")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "SAVE20", "orderAmount": 99999.00 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SAVE20"))
                .andExpect(jsonPath("$.subtotal").value(200.00))
                .andExpect(jsonPath("$.discountAmount").value(40.00))
                .andExpect(jsonPath("$.totalAfterDiscount").value(160.00))
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.message").value("Coupon applied successfully"));

        verify(couponService).validateCoupon(eq("alice@example.com"), any(CouponValidateRequest.class));
    }

    @Test
    void validateWithEmptyCartReturnsValidFalse() throws Exception {
        CouponPreviewResponse preview = new CouponPreviewResponse(
                "SAVE20",
                new BigDecimal("0.00"),
                new BigDecimal("0.00"),
                new BigDecimal("0.00"),
                false,
                "Your cart is empty");

        when(couponService.validateCoupon(eq("alice@example.com"), any(CouponValidateRequest.class)))
                .thenReturn(preview);

        mockMvc.perform(post("/api/coupons/validate")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "SAVE20" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.subtotal").value(0.00))
                .andExpect(jsonPath("$.message").value("Your cart is empty"));
    }
}
