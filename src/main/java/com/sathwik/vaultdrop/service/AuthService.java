package com.sathwik.vaultdrop.service;

import com.sathwik.vaultdrop.dto.AuthDtos.*;
import com.sathwik.vaultdrop.entity.UserEntity;
import com.sathwik.vaultdrop.exception.ApiException;
import com.sathwik.vaultdrop.repository.UserRepository;
import com.sathwik.vaultdrop.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByUsername(req.username())) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already taken");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }

        UserEntity user = new UserEntity(
                req.username().trim(),
                req.email().trim().toLowerCase(),
                passwordEncoder.encode(req.password())
        );
        userRepository.save(user);
        return new AuthResponse(jwtService.generateToken(user.getUsername()), user.getUsername());
    }

    public AuthResponse login(LoginRequest req) {
        UserEntity user = userRepository.findByUsername(req.username().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        return new AuthResponse(jwtService.generateToken(user.getUsername()), user.getUsername());
    }
}
