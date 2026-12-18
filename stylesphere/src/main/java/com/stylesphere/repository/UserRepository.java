package com.stylesphere.repository;

import com.stylesphere.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    // Used at login: find the user with this email, if any
    Optional<User> findByEmail(String email);

    // Used at registration: is this email already taken?
    boolean existsByEmail(String email);
}