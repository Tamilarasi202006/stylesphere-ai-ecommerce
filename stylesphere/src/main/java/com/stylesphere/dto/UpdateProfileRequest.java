package com.stylesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for PUT /api/profile.
 * Only the display name can be updated; email and role are never accepted.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Name is required.")
        @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters.")
        String name
) {}
