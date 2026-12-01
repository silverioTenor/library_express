package org.libraryexpress.infrastructure.security.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.user.enums.Role;

public final class NimbusTokenIssuer implements TokenIssuer {

    private final JwtKeySet keySet;
    private final JwtSettings settings;
    private final Clock clock;
    private final JWSSigner signer;

    public NimbusTokenIssuer(JwtKeySet keySet, JwtSettings settings, Clock clock) {
        this.keySet = keySet;
        this.settings = settings;
        this.clock = clock;
        try {
            this.signer = new ECDSASigner(keySet.signingKey());
        } catch (JOSEException e) {
            throw new IllegalStateException("Fatal Boot Error: the current JWT key cannot be used for signing.", e);
        }
    }

    @Override
    public IssuedToken issueAccess(UUID userId, Role role, Session session) {
        Instant now = clock.instant();
        Instant expiresAt = expiryOf(TokenType.ACCESS, session, now);
        JWTClaimsSet claims = baseClaims(TokenType.ACCESS, session, now, expiresAt)
                .subject(userId.toString())
                .claim("role", role.name())
                .build();
        return new IssuedToken(sign(TokenType.ACCESS, claims), expiresAt);
    }

    @Override
    public IssuedToken issueRefresh(Session session) {
        Instant expiresAt = expiryOf(TokenType.REFRESH, session, clock.instant());
        JWTClaimsSet claims = baseClaims(TokenType.REFRESH, session).build();

        return new IssuedToken(sign(TokenType.REFRESH, claims), expiresAt);
    }

    @Override
    public IssuedToken issueActivation(Session session) {
        Instant now = clock.instant();
        Instant expiresAt = session.getExpiresAt();
        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Cannot issue a token for a session that has already expired.");
        }
        JWTClaimsSet claims =
                baseClaims(TokenType.ACTIVATION, session, now, expiresAt).build();

        return new IssuedToken(sign(TokenType.ACTIVATION, claims), expiresAt);
    }

    private JWTClaimsSet.Builder baseClaims(TokenType type, Session session) {
        Instant now = clock.instant();
        Instant expiresAt = min(now.plus(type.ttl(settings)), session.getExpiresAt());

        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Cannot issue a token for a session that has already expired.");
        }

        return new JWTClaimsSet.Builder()
                .issuer(settings.issuer())
                .audience(type.audience(settings))
                .claim("sid", session.getId().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt));
    }

    private Instant expiryOf(TokenType type, Session session, Instant now) {
        Instant expiresAt = min(now.plus(type.ttl(settings)), session.getExpiresAt());

        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Cannot issue a token for a session that has already expired.");
        }
        return expiresAt;
    }

    private JWTClaimsSet.Builder baseClaims(TokenType type, Session session, Instant now, Instant expiresAt) {
        return new JWTClaimsSet.Builder()
                .issuer(settings.issuer())
                .audience(type.audience(settings))
                .claim("sid", session.getId().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt));
    }

    private String sign(TokenType type, JWTClaimsSet claims) {
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .keyID(keySet.signingKey().getKeyID())
                .type(type.joseType())
                .build();

        try {
            SignedJWT jwt = new SignedJWT(header, claims);
            jwt.sign(signer);
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Unable to sign the JWT.", e);
        }
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
