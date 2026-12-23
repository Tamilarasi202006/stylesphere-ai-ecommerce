package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.AiController;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.AiServiceUnavailableException;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.AiServiceClient;
import java.util.Map;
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
 * MockMvc and client tests for /api/ai/** proxy endpoints and 503 downtime handling.
 */
@WebMvcTest(controllers = AiController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class AiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AiServiceClient aiServiceClient;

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
    void aiEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(post("/api/ai/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "Hi"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aiEndpointsForwardRequestsForAuthenticatedUser() throws Exception {
        when(aiServiceClient.recommendOutfit(anyMap())).thenReturn(Map.of("totalPrice", "2500.00"));
        when(aiServiceClient.recommendOccasion(anyMap())).thenReturn(Map.of("occasion", "Wedding"));
        when(aiServiceClient.recommendBudget(anyMap())).thenReturn(Map.of("savingsAmount", "200.00"));
        when(aiServiceClient.recommendAlternatives(anyMap())).thenReturn(Map.of("alternatives", java.util.List.of()));
        when(aiServiceClient.recommendSearch(anyMap())).thenReturn(Map.of("totalMatches", 1));
        when(aiServiceClient.assistantChat(anyMap())).thenReturn(Map.of("detectedIntent", "greeting"));

        mockMvc.perform(post("/api/ai/recommend/outfit")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value("2500.00"));

        mockMvc.perform(post("/api/ai/recommend/occasion")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"occasion\": \"Wedding\", \"budget\": 8000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occasion").value("Wedding"));

        mockMvc.perform(post("/api/ai/recommend/budget")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"budget\": 5000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savingsAmount").value("200.00"));

        mockMvc.perform(post("/api/ai/recommend/alternatives")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alternatives").isArray());

        mockMvc.perform(post("/api/ai/recommend/search")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\": \"red dress\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(1));

        mockMvc.perform(post("/api/ai/assistant/chat")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"Hi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIntent").value("greeting"));
    }

    @Test
    void aiServiceDowntimeReturns503ApiError() throws Exception {
        when(aiServiceClient.assistantChat(anyMap()))
                .thenThrow(new AiServiceUnavailableException(
                        "AI service is temporarily unavailable. Please try again later."));

        mockMvc.perform(post("/api/ai/assistant/chat")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"Hi\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message")
                        .value("AI service is temporarily unavailable. Please try again later."));
    }

    @Test
    void aiServiceClientThrowsUnavailableWhenServerCannotBeReached() {
        // Unreachable local port simulates FastAPI service being down
        AiServiceClient client = new AiServiceClient("http://127.0.0.1:1", 500, 500);
        assertThrows(AiServiceUnavailableException.class,
                () -> client.assistantChat(Map.of("message", "Hi")));
    }
}
