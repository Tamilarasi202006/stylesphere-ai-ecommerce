package com.stylesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for PUT /api/profile/password.
 * Matches RegisterRequest password length constraints (6 to 72 characters).
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required.")
        String currentPassword,

        @NotBlank(message = "New password is required.")
        @Size(min = 6, max = 72, message = "Password must be between 6 and 72 characters.")
        String newPassword,

        @NotBlank(message = "Confirm password is required.")
        String confirmPassword
) {}
