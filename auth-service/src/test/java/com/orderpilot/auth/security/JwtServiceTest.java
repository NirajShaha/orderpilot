package com.orderpilot.auth.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.orderpilot.auth.config.JwtProperties;
import com.orderpilot.auth.user.Role;
import com.orderpilot.auth.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "unit-test-jwt-secret-that-is-at-least-32-bytes-long";
    private static final String ISSUER = "orderpilot-test";

    private JwtService jwtService;
    private JwtDecoder decoder;
    private User user;

    @BeforeEach
    void setUp() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtProperties properties = new JwtProperties(SECRET, ISSUER, Duration.ofMinutes(30));
        jwtService = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), properties);

        NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        nimbusDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        decoder = nimbusDecoder;

        user = new User("ada@example.com", "hashed-password", "Ada Lovelace", Role.ADMIN);
    }

    @Test
    void issueCreatesSignedHs256TokenWithIdentityClaims() {
        Instant before = Instant.now();

        JwtService.IssuedToken issued = jwtService.issue(user);
        Jwt jwt = decoder.decode(issued.value());

        assertEquals(ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(user.getId().toString(), jwt.getSubject());
        assertEquals("ada@example.com", jwt.getClaimAsString("email"));
        assertEquals("Ada Lovelace", jwt.getClaimAsString("name"));
        assertEquals("ADMIN", jwt.getClaimAsString("role"));
        assertEquals("HS256", jwt.getHeaders().get("alg"));
        assertEquals(issued.expiresAt().getEpochSecond(), jwt.getExpiresAt().getEpochSecond());
        assertTrue(jwt.getIssuedAt().isAfter(before.minusSeconds(1)));
        assertTrue(issued.expiresAt().isAfter(before.plusSeconds(29 * 60)));
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService.IssuedToken issued = jwtService.issue(user);
        SecretKey otherKey = new SecretKeySpec(
                "another-secret-that-is-also-long-enough-for-hs256".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        NimbusJwtDecoder otherDecoder = NimbusJwtDecoder.withSecretKey(otherKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        assertThrows(JwtException.class, () -> otherDecoder.decode(issued.value()));
    }
}
