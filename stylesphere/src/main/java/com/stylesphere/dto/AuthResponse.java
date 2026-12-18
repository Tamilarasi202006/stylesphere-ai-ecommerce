package com.stylesphere.dto;

import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;

/**
 * Response payload returned after successful registration or login.
 * Contains the signed JWT and basic non-sensitive user details.
 */
public record AuthResponse(
        String token,
        String tokenType,
        Long id,
        String name,
        String email,
        Role role
) {
    /** Builds a Bearer token response for the given user. */
    public static AuthResponse of(String token, User user) {
        return new AuthResponse(
                token,
                "Bearer",
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        );
    }
}
