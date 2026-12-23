package com.stylesphere.dto;

import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;

/**
 * Authenticated user's profile returned by /api/profile.
 * Never exposes passwordHash.
 */
public record ProfileResponse(
        Long id,
        String name,
        String email,
        Role role
) {
    public static ProfileResponse from(User user) {
        return new ProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        );
    }
}
