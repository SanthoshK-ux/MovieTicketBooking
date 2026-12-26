package com.moviebooking.service;

import com.moviebooking.model.Role;
import com.moviebooking.model.User;
import com.moviebooking.repository.UserRepository;
import org.springframework.lang.NonNull;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------------------------------------------------------------- register

    @Transactional
    public User register(String name, String email, String password, String confirmPassword) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (userRepository.existsByEmail(email.trim().toLowerCase())) {
            throw new IllegalStateException("An account with this email already exists.");
        }
        User user = new User(name.trim(),
                email.trim().toLowerCase(),
                passwordEncoder.encode(password),
                Role.CUSTOMER);
        return userRepository.save(user);
    }

    // -------------------------------------------------------- change password

    @Transactional
    public void changePassword(@NonNull String email,
                               String currentPassword,
                               String newPassword,
                               String confirmPassword) {
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException("Current password is required.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("New passwords do not match.");
        }
        User user = findByEmail(email);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException("New password must be different from the current one.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    // ---------------------------------------------------------------- helpers

    public @NonNull User findByEmail(@NonNull String email) {
        return java.util.Objects.requireNonNull(userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found.")));
    }
}
