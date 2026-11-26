package com.docuquery.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder jwtEncoder;

    public String generateToken(Long userId, String email) {

        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(1800); // 30 minutes

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("docuquery")
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiry)
                .claim("email", email)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}