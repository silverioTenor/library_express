package org.libraryexpress.infrastructure.security.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;
import org.libraryexpress.domain.auth.entity.Session;

class JwtTestFixtures {

    static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

    private JwtTestFixtures() {}

    static Clock clockAt(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    static JwtSettings settings() {
        return new JwtSettings(
                "library-express",
                "library-express-api",
                "library-express-auth",
                Duration.ofMinutes(60),
                Duration.ofMinutes(60));
    }

    static ECKey newKey() {
        return newKey(Curve.P_256, JWSAlgorithm.ES256);
    }

    static ECKey newKey(Curve curve, JWSAlgorithm algorithm) {
        try {
            return new ECKeyGenerator(curve)
                    .keyID(UUID.randomUUID().toString())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(algorithm)
                    .generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    static Session sessionCreatedAt(Instant instant) {
        return Session.create(UUID.randomUUID(), clockAt(instant));
    }

    static JWTClaimsSet.Builder accessClaims(UUID userId, UUID sessionId) {
        return new JWTClaimsSet.Builder()
                .issuer("library-express")
                .audience("library-express-api")
                .subject(userId.toString())
                .claim("role", "ADMIN")
                .claim("sid", sessionId.toString())
                .issueTime(Date.from(NOW))
                .expirationTime(Date.from(NOW.plus(Duration.ofMinutes(60))));
    }

    static String sign(ECKey key, JWSAlgorithm algorithm, String typ, JWTClaimsSet claims) {
        try {
            JWSHeader header = new JWSHeader.Builder(algorithm)
                    .keyID(key.getKeyID())
                    .type(new JOSEObjectType(typ))
                    .build();
            SignedJWT jwt = new SignedJWT(header, claims);
            jwt.sign(new ECDSASigner(key));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
