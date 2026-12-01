package org.libraryexpress.infrastructure.security.jwt;

import java.time.Duration;

public record JwtSettings(
        String issuer,
        String accessAudience,
        String refreshAudience,
        String activationAudience,
        Duration accessTtl,
        Duration refreshTtl,
        Duration activationTtl) {

    public JwtSettings(
            String issuer, String accessAudience, String refreshAudience, Duration accessTtl, Duration refreshTtl) {
        this(
                issuer,
                accessAudience,
                refreshAudience,
                "library-express-activation",
                accessTtl,
                refreshTtl,
                Duration.ofHours(12));
    }

    public JwtSettings {
        if (isBlank(issuer) || isBlank(accessAudience) || isBlank(refreshAudience) || isBlank(activationAudience)) {
            throw new IllegalArgumentException("JWT issuer and audiences must not be blank.");
        }
        if (accessTtl == null
                || accessTtl.isZero()
                || accessTtl.isNegative()
                || refreshTtl == null
                || refreshTtl.isZero()
                || refreshTtl.isNegative()
                || activationTtl == null
                || activationTtl.isZero()
                || activationTtl.isNegative()) {
            throw new IllegalArgumentException("JWT lifetimes must be positive.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
