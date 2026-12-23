package com.stylesphere.service;

import com.stylesphere.dto.ChangePasswordRequest;
import com.stylesphere.dto.ProfileResponse;
import com.stylesphere.dto.UpdateProfileRequest;

/**
 * Business operations for the logged-in user's profile management.
 */
public interface ProfileService {

    ProfileResponse getProfile(String userEmail);

    ProfileResponse updateProfile(String userEmail, UpdateProfileRequest request);

    void changePassword(String userEmail, ChangePasswordRequest request);
}
