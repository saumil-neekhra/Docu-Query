package com.docuquery.service;

import com.docuquery.dto.AuthResponse;
import com.docuquery.dto.LoginRequest;
import com.docuquery.dto.RegisterRequest;
import com.docuquery.entity.UserEntity;
import com.docuquery.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public UserEntity register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,   // 409 Resource already exist
                    "Email is already registered"
            );
        }

        UserEntity user = new UserEntity();

        user.setEmail(email);

        // Never store the original password.
        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        return userRepository.save(user);
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();

        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                ));

        if (!passwordEncoder.matches(
                request.password(),
                user.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail()
        );

        return new AuthResponse(
                token,
                "Bearer",
                1800,
                user.getId(),
                user.getEmail()
        );
    }
}