package com.docuquery.config;

import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
public class JwtConfig {

    @Bean
    public SecretKey jwtSecretKey(
            @Value("${app.jwt.secret}") String secret) {

//        Whenever your code needs to save text to a file, send it over the internet, or encrypt it,
//        you must translate that String into a byte[] (an array of numbers).
//        StandardCharsets.UTF_8 is the dictionary that tells Java which numbers represent which letters.
//        Java Memory -> String
//        Everywhere else -> convert it into bytes. ex -> sending over API,
//        Storing in Database, Saving to file
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);  

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 32 bytes"
            );
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
//        HmacSHA256 only use bytes not string
//        Creates the cryptographic key and a JwtEncoder that signs tokens using HMAC-SHA256 (HS256).
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
//        NimbusJwtEncoder  ->  JwtEncode interface implementation used to generate & sign JWT.

//        Security context. Provides additional information necessary for processing a JOSE object.
//        Identifier of the message producer (e.g. OpenID Connect issuer)
//        to retrieve its public key to verify the JWS signature.
//        Indicator whether the message was received over a secure channel (e.g. TLS/SSL)
//        which is essential for processing unsecured (plain) JOSE objects.

//        ImmutableSecret -> it is just a immutable class used to carry key
//        to encode since encoder always expect a group of key and we are s
//        ending only one se we are using this.
        return new NimbusJwtEncoder(
                new ImmutableSecret<SecurityContext>(jwtSecretKey)
        );
    }

    @Bean
//    JwtDecoder verifies incoming JWTs and converts them into Spring Security's Jwt object.
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator(
                JwtValidators.createDefaultWithIssuer("docuquery")
        );

        return decoder;
    }
}