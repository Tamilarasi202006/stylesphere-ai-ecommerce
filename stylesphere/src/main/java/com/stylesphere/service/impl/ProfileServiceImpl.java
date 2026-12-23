package com.stylesphere.service.impl;

import com.stylesphere.dto.ChangePasswordRequest;
import com.stylesphere.dto.ProfileResponse;
import com.stylesphere.dto.UpdateProfileRequest;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements profile lookup, display-name update, and BCrypt password change
 * strictly for the currently authenticated user.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileServiceImpl implements ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public ProfileResponse getProfile(String userEmail) {
        return ProfileResponse.from(getUser(userEmail));
    }

    @Override
    @Transactional
    public ProfileResponse updateProfile(String userEmail, UpdateProfileRequest request) {
        String trimmedName = request.name().trim();
        if (trimmedName.length() < 2 || trimmedName.length() > 100) {
            throw new IllegalArgumentException("Name must be between 2 and 100 characters.");
        }

        User user = getUser(userEmail);
        user.setName(trimmedName);
        return ProfileResponse.from(userRepository.saveAndFlush(user));
    }

    @Override
    @Transactional
    public void changePassword(String userEmail, ChangePasswordRequest request) {
        User user = getUser(userEmail);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw new IllegalArgumentException("New password must be different from current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
