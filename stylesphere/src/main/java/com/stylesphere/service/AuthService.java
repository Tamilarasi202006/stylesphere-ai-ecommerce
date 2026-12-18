package com.stylesphere.service;

import com.stylesphere.dto.AuthResponse;
import com.stylesphere.dto.LoginRequest;
import com.stylesphere.dto.RegisterRequest;

/**
 * Handles user registration and login authentication.
 */
public interface AuthService {

    /** Registers a new CUSTOMER account and returns its JWT response. */
    AuthResponse register(RegisterRequest request);

    /** Authenticates existing user credentials and returns a JWT response. */
    AuthResponse login(LoginRequest request);
}
