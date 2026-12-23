package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.ProfileController;
import com.stylesphere.dto.ChangePasswordRequest;
import com.stylesphere.dto.ProfileResponse;
import com.stylesphere.dto.UpdateProfileRequest;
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
import com.stylesphere.service.ProfileService;
import com.stylesphere.service.impl.ProfileServiceImpl;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * MockMvc and service unit tests for /api/profile and /api/profile/password.
 */
@WebMvcTest(controllers = ProfileController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ProfileService profileService;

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
    void getProfileRequiresTokenAndNeverExposesPasswordHash() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        when(profileService.getProfile("alice@example.com"))
                .thenReturn(new ProfileResponse(2L, "Alice", "alice@example.com", Role.CUSTOMER));

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void updateProfileUpdatesNameAndIgnoresEmailAndRole() throws Exception {
        when(profileService.updateProfile(eq("alice@example.com"), any(UpdateProfileRequest.class)))
                .thenReturn(new ProfileResponse(2L, "Alice Updated", "alice@example.com", Role.CUSTOMER));

        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alice Updated",
                                  "email": "hacked@example.com",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        verify(profileService).updateProfile("alice@example.com", new UpdateProfileRequest("Alice Updated"));
    }

    @Test
    void changePasswordReturns204And400OnErrors() throws Exception {
        doNothing().when(profileService).changePassword(eq("alice@example.com"), any(ChangePasswordRequest.class));

        mockMvc.perform(put("/api/profile/password")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "oldPassword1",
                                  "newPassword": "newPassword2",
                                  "confirmPassword": "newPassword2"
                                }
                                """))
                .andExpect(status().isNoContent());

        doThrow(new IllegalArgumentException("Current password is incorrect"))
                .when(profileService).changePassword(eq("alice@example.com"), any(ChangePasswordRequest.class));

        mockMvc.perform(put("/api/profile/password")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "wrongPassword",
                                  "newPassword": "newPassword2",
                                  "confirmPassword": "newPassword2"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    void profileServiceValidatesAndEncodesPasswordWithBCrypt() {
        UserRepository repo = mock(UserRepository.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        ProfileServiceImpl service = new ProfileServiceImpl(repo, encoder);

        String oldHash = encoder.encode("oldSecret123");
        User user = new User();
        user.setId(2L);
        user.setName("Alice");
        user.setEmail("alice@example.com");
        user.setPasswordHash(oldHash);
        user.setRole(Role.CUSTOMER);

        when(repo.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(repo.saveAndFlush(user)).thenReturn(user);

        // Wrong current password
        IllegalArgumentException wrongEx = assertThrows(IllegalArgumentException.class, () ->
                service.changePassword("alice@example.com",
                        new ChangePasswordRequest("wrongPass123", "newSecret456", "newSecret456")));
        assertEquals("Current password is incorrect", wrongEx.getMessage());

        // Mismatch
        IllegalArgumentException mismatchEx = assertThrows(IllegalArgumentException.class, () ->
                service.changePassword("alice@example.com",
                        new ChangePasswordRequest("oldSecret123", "newSecret456", "different789")));
        assertEquals("Passwords do not match", mismatchEx.getMessage());

        // Same as current
        assertThrows(IllegalArgumentException.class, () ->
                service.changePassword("alice@example.com",
                        new ChangePasswordRequest("oldSecret123", "oldSecret123", "oldSecret123")));

        // Success updates hash
        service.changePassword("alice@example.com",
                new ChangePasswordRequest("oldSecret123", "newSecret456", "newSecret456"));

        assertNotEquals(oldHash, user.getPasswordHash());
        assertTrue(encoder.matches("newSecret456", user.getPasswordHash()));
    }
}
