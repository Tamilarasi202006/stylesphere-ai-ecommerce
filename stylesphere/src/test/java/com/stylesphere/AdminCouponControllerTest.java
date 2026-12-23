package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.AdminCouponController;
import com.stylesphere.dto.CouponRequest;
import com.stylesphere.dto.CouponResponse;
import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.repository.CouponRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.CartService;
import com.stylesphere.service.CouponCalculator;
import com.stylesphere.service.CouponService;
import com.stylesphere.service.impl.CouponServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
 * MockMvc tests for AdminCouponController covering 201 create, 403 for customer,
 * 409 duplicate, 400 for percentage > 100, and PATCH /active soft toggle.
 */
@WebMvcTest(controllers = AdminCouponController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AdminCouponControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CouponService couponService;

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
    void createCouponReturns201ForAdmin() throws Exception {
        CouponResponse response = new CouponResponse(
                10L, "SAVE20", DiscountType.PERCENTAGE, new BigDecimal("20.00"),
                new BigDecimal("100.00"), new BigDecimal("50.00"), 10, 0, true,
                null, LocalDateTime.of(2026, 12, 23, 13, 0));

        when(couponService.createCoupon(any(CouponRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "save20",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 20.00,
                                  "minOrderAmount": 100.00,
                                  "maxDiscountAmount": 50.00,
                                  "usageLimit": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("SAVE20"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createCouponReturns403ForCustomer() throws Exception {
        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "SAVE20",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 20.00
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void createDuplicateCouponReturns409AndOverHundredPercentReturns400() throws Exception {
        when(couponService.createCoupon(any(CouponRequest.class)))
                .thenThrow(new ConflictException("Coupon code 'SAVE20' already exists"));

        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "SAVE20",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 20.00
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        when(couponService.createCoupon(any(CouponRequest.class)))
                .thenThrow(new IllegalArgumentException("Percentage discount value must not exceed 100"));

        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "BAD150",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 150.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void patchActiveTogglesCouponState() throws Exception {
        CouponResponse response = new CouponResponse(
                10L, "SAVE20", DiscountType.PERCENTAGE, new BigDecimal("20.00"),
                null, null, null, 0, false,
                null, LocalDateTime.of(2026, 12, 23, 13, 0));

        when(couponService.setCouponActive(10L, false)).thenReturn(response);

        mockMvc.perform(patch("/api/admin/coupons/10/active")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "active": false }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        verify(couponService).setCouponActive(10L, false);
    }

    @Test
    void createFixedCouponDefaultsMissingMinOrderAmountAndActive() throws Exception {
        CouponRepository repo = mock(CouponRepository.class);
        CartService cartService = mock(CartService.class);
        CouponServiceImpl realService = new CouponServiceImpl(repo, new CouponCalculator(), cartService);
        when(repo.existsByCode("FLAT5000")).thenReturn(false);
        when(repo.saveAndFlush(any(Coupon.class))).thenAnswer(inv -> {
            Coupon c = inv.getArgument(0);
            c.setId(20L);
            return c;
        });

        CouponResponse saved = realService.createCoupon(new CouponRequest(
                "flat5000", DiscountType.FIXED, new BigDecimal("5000"),
                null, null, null, null, null));

        assertEquals("FLAT5000", saved.code());
        assertEquals(new BigDecimal("0.00"), saved.minOrderAmount());
        assertTrue(saved.active());

        // Also verify HTTP 201 JSON response via MockMvc
        when(couponService.createCoupon(any(CouponRequest.class))).thenReturn(saved);
        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "FLAT5000",
                                  "discountType": "FIXED",
                                  "discountValue": 5000
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minOrderAmount").value(0.00))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createFixedCouponWithMaxDiscountAmountReturns400() throws Exception {
        CouponRepository repo = mock(CouponRepository.class);
        CartService cartService = mock(CartService.class);
        CouponServiceImpl realService = new CouponServiceImpl(repo, new CouponCalculator(), cartService);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                realService.createCoupon(new CouponRequest(
                        "FLAT100", DiscountType.FIXED, new BigDecimal("100"),
                        null, new BigDecimal("50"), null, true, null)));
        assertEquals("maxDiscountAmount is not allowed for FIXED coupons", ex.getMessage());

        when(couponService.createCoupon(any(CouponRequest.class))).thenThrow(ex);
        mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "FLAT100",
                                  "discountType": "FIXED",
                                  "discountValue": 100,
                                  "maxDiscountAmount": 50
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("maxDiscountAmount is not allowed for FIXED coupons"));
    }
}
