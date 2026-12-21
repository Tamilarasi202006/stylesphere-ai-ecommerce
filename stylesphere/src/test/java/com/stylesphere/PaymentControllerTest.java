package com.stylesphere;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.PaymentController;
import com.stylesphere.dto.PayOrderRequest;
import com.stylesphere.dto.PaymentResponse;
import com.stylesphere.dto.SimulatedOutcome;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.PaymentMethod;
import com.stylesphere.entity.PaymentStatus;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.exception.PaymentFailedException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.PaymentService;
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
 * MockMvc tests for PaymentController with a mocked PaymentService.
 * Covers 401 without token, payment success 200, failure 402, double pay 409,
 * other user 404, and latest payment lookup.
 */
@WebMvcTest(controllers = PaymentController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private PaymentService paymentService;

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
    void paymentEndpointsRequireTokenAndReturn401() throws Exception {
        mockMvc.perform(post("/api/orders/100/pay"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/orders/100/payment"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void payOrderSuccessReturns200WithConfirmedOrderAndTransactionRef() throws Exception {
        PaymentResponse successResponse = new PaymentResponse(
                1L,
                100L,
                OrderStatus.CONFIRMED,
                new BigDecimal("180.00"),
                PaymentMethod.COD,
                PaymentStatus.SUCCESS,
                "SIM-abc123",
                null,
                LocalDateTime.of(2026, 12, 18, 18, 40));

        when(paymentService.payOrder(eq("alice@example.com"), eq(100L), isNull()))
                .thenReturn(successResponse);

        mockMvc.perform(post("/api/orders/100/pay")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(100))
                .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.amount").value(180.00))
                .andExpect(jsonPath("$.transactionRef").value("SIM-abc123"))
                .andExpect(jsonPath("$.failureReason").doesNotExist());

        verify(paymentService).payOrder("alice@example.com", 100L, null);
    }

    @Test
    void payOrderFailureReturns402ApiError() throws Exception {
        when(paymentService.payOrder(
                eq("alice@example.com"),
                eq(100L),
                eq(new PayOrderRequest(SimulatedOutcome.FAIL))))
                .thenThrow(new PaymentFailedException("Simulated payment failure"));

        mockMvc.perform(post("/api/orders/100/pay")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"simulatedOutcome": "FAIL"}
                                """))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("Payment Required"))
                .andExpect(jsonPath("$.message").value("Simulated payment failure"))
                .andExpect(jsonPath("$.path").value("/api/orders/100/pay"));
    }

    @Test
    void doublePayReturns409AndOtherUsersOrderReturns404() throws Exception {
        when(paymentService.payOrder(
                eq("alice@example.com"),
                eq(100L),
                eq(new PayOrderRequest(SimulatedOutcome.SUCCESS))))
                .thenThrow(new ConflictException("Order has already been paid"));

        mockMvc.perform(post("/api/orders/100/pay")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"simulatedOutcome": "SUCCESS"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));

        when(paymentService.payOrder(eq("alice@example.com"), eq(999L), isNull()))
                .thenThrow(new ResourceNotFoundException("Order", 999L));

        mockMvc.perform(post("/api/orders/999/pay")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void getLatestPaymentReturnsPaymentOr404() throws Exception {
        PaymentResponse latest = new PaymentResponse(
                2L,
                100L,
                OrderStatus.PLACED,
                new BigDecimal("180.00"),
                PaymentMethod.COD,
                PaymentStatus.FAILED,
                "SIM-fail-1",
                "Simulated payment failure",
                LocalDateTime.of(2026, 12, 18, 18, 41));

        when(paymentService.getLatestPayment("alice@example.com", 100L)).thenReturn(latest);

        mockMvc.perform(get("/api/orders/100/payment")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value("Simulated payment failure"));

        when(paymentService.getLatestPayment("alice@example.com", 101L))
                .thenThrow(new ResourceNotFoundException("Payment not found for order id 101"));

        mockMvc.perform(get("/api/orders/101/payment")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
