package com.stylesphere.controller;

import com.stylesphere.dto.ProfileResponse;
import com.stylesphere.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ADMIN-only read-only user directory endpoint under /api/admin/users.
 * Maps to ProfileResponse so passwordHash is never exposed.
 */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserRepository userRepository;

    @GetMapping
    public List<ProfileResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(ProfileResponse::from)
                .toList();
    }
}
