package com.sathwik.vaultdrop.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "TestSecretKeyForVaultDropUnitTestsAtLeast32BytesLong",
            3600000
    );

    @Test
    void generateAndValidateToken_succeedsForMatchingUser() {
        String token = jwtService.generateToken("sathwik");
        assertNotNull(token);
        assertEquals("sathwik", jwtService.extractUsername(token));
        assertTrue(jwtService.isTokenValid(token, "sathwik"));
        assertFalse(jwtService.isTokenValid(token, "otheruser"));
    }

    @Test
    void expiredToken_isRejected() {
        JwtService shortLived = new JwtService(
                "TestSecretKeyForVaultDropUnitTestsAtLeast32BytesLong",
                -1000
        );
        String token = shortLived.generateToken("sathwik");
        assertFalse(shortLived.isTokenValid(token, "sathwik"));
    }
}
