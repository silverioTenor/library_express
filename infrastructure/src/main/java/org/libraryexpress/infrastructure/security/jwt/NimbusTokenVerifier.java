package org.libraryexpress.infrastructure.security.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.BadJWTException;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.jwt.proc.JWTClaimsSetVerifier;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.libraryexpress.domain.auth.security.AccessClaims;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.domain.user.enums.Role;

/**
 * Verifies ES256 tokens. The algorithm is pinned (the token's alg header is never trusted), the key is chosen by kid
 * among the current and previous public keys, and each token type has its own typ header, audience and claims.
 */
public final class NimbusTokenVerifier implements TokenVerifier {

    private static final CustomLogger LOG = CustomLoggerFactory.getLogger(NimbusTokenVerifier.class);

    private final Map<TokenType, ConfigurableJWTProcessor<SecurityContext>> processors = new EnumMap<>(TokenType.class);

    public NimbusTokenVerifier(JwtKeySet keySet, JwtSettings settings, Clock clock) {
        var keySource = new ImmutableJWKSet<SecurityContext>(new JWKSet(keySet.publicKeys()));

        for (TokenType type : TokenType.values()) {
            ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
            processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.ES256, keySource));
            processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(type.joseType()));
            processor.setJWTClaimsSetVerifier(
                    new StrictClaimsVerifier(settings.issuer(), type.audience(settings), type.requiredClaims(), clock));
            processors.put(type, processor);
        }
    }

    @Override
    public AccessClaims verifyAccess(String token) {
        JWTClaimsSet claims = process(TokenType.ACCESS, token);
        try {
            return new AccessClaims(
                    UUID.fromString(claims.getSubject()),
                    Role.valueOf(claims.getStringClaim("role")),
                    UUID.fromString(claims.getStringClaim("sid")));
        } catch (IllegalArgumentException | ParseException e) {
            throw reject(TokenType.ACCESS, "malformed claims");
        }
    }

    @Override
    public UUID verifyRefresh(String token) {
        JWTClaimsSet claims = process(TokenType.REFRESH, token);
        try {
            return UUID.fromString(claims.getStringClaim("sid"));
        } catch (IllegalArgumentException | ParseException e) {
            throw reject(TokenType.REFRESH, "malformed claims");
        }
    }

    @Override
    public UUID verifyActivation(String token) {
        JWTClaimsSet claims = process(TokenType.ACTIVATION, token);
        try {
            return UUID.fromString(claims.getStringClaim("sid"));
        } catch (IllegalArgumentException | ParseException e) {
            throw reject(TokenType.ACTIVATION, "malformed claims");
        }
    }

    private JWTClaimsSet process(TokenType type, String token) {
        if (token == null || token.isBlank()) {
            throw reject(type, "empty token");
        }

        try {
            return processors.get(type).process(token, null);
        } catch (ParseException | BadJOSEException | JOSEException e) {
            throw reject(type, e.getMessage());
        }
    }

    private static InvalidCredentialsException reject(TokenType type, String reason) {
        LOG.debug("Token rejected [{}]: {}", type, reason);
        return new InvalidCredentialsException();
    }

    /** Exact issuer and audience, mandatory claims, and expiry against the injected clock. */
    private record StrictClaimsVerifier(String issuer, String audience, Set<String> requiredClaims, Clock clock)
            implements JWTClaimsSetVerifier<SecurityContext> {

        @Override
        public void verify(JWTClaimsSet claims, SecurityContext context) throws BadJWTException {
            for (String name : requiredClaims) {
                if (claims.getClaim(name) == null) {
                    throw new BadJWTException("Missing claim: " + name);
                }
            }

            if (!issuer.equals(claims.getIssuer())) {
                throw new BadJWTException("Unexpected issuer");
            }

            List<String> audiences = claims.getAudience();
            if (audiences == null || audiences.size() != 1 || !audience.equals(audiences.get(0))) {
                throw new BadJWTException("Unexpected audience");
            }

            Instant expiresAt = claims.getExpirationTime().toInstant();
            if (!clock.instant().isBefore(expiresAt)) {
                throw new BadJWTException("Expired JWT");
            }
        }
    }
}
