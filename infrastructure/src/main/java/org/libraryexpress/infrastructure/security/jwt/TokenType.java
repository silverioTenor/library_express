package org.libraryexpress.infrastructure.security.jwt;

import com.nimbusds.jose.JOSEObjectType;
import java.time.Duration;
import java.util.Set;

/** Token kinds. Each one has its own JOSE typ header, audience, lifetime and mandatory claims. */
enum TokenType {
    ACCESS("at+jwt", Set.of("sub", "role", "sid", "iss", "aud", "iat", "exp")),
    REFRESH("refresh+jwt", Set.of("sid", "iss", "aud", "iat", "exp")),
    ACTIVATION("activation+jwt", Set.of("sid", "iss", "aud", "iat", "exp"));

    private final JOSEObjectType joseType;
    private final Set<String> requiredClaims;

    TokenType(String typ, Set<String> requiredClaims) {
        this.joseType = new JOSEObjectType(typ);
        this.requiredClaims = requiredClaims;
    }

    JOSEObjectType joseType() {
        return joseType;
    }

    Set<String> requiredClaims() {
        return requiredClaims;
    }

    String audience(JwtSettings settings) {
        return switch (this) {
            case ACCESS -> settings.accessAudience();
            case REFRESH -> settings.refreshAudience();
            case ACTIVATION -> settings.activationAudience();
        };
    }

    Duration ttl(JwtSettings settings) {
        return switch (this) {
            case ACCESS -> settings.accessTtl();
            case REFRESH -> settings.refreshTtl();
            case ACTIVATION -> settings.activationTtl();
        };
    }
}
