package org.libraryexpress.infrastructure.security.jwt;

import java.time.Duration;

public record JwtSettings(
        String issuer, String accessAudience, String refreshAudience, Duration accessTtl, Duration refreshTtl) {

    public JwtSettings {
        if (isBlank(issuer) || isBlank(accessAudience) || isBlank(refreshAudience)) {
            throw new IllegalArgumentException("JWT issuer and audiences must not be blank.");
        }
        if (accessTtl == null
                || accessTtl.isZero()
                || accessTtl.isNegative()
                || refreshTtl == null
                || refreshTtl.isZero()
                || refreshTtl.isNegative()) {
            throw new IllegalArgumentException("JWT lifetimes must be positive.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
