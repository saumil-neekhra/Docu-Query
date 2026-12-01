package com.docuquery.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.JwsHeader;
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

        JwtClaimsSet claims = JwtClaimsSet.builder()      // Payload
                .issuer("docuquery")
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiry)
                .claim("email", email)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();   // Header

        return jwtEncoder.encode(       // Secert-Key Already Configured in JwtConfig
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();    // return Jwt Token in String
    }

//    JwsHeader defines how the token is signed, while JwtClaimsSet defines what information the token contains.
//    JwsHeader represents the metadata of a signed JWT, particularly its signing algorithm.
//    In our application, we use HS256 to sign tokens using a shared secret key.
}