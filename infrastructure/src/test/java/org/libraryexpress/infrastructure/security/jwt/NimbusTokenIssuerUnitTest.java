package org.libraryexpress.infrastructure.security.jwt;

import static org.junit.jupiter.api.Assertions.*;
import static org.libraryexpress.infrastructure.security.jwt.JwtTestFixtures.*;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.infrastructure.UnitTest;

@UnitTest
@DisplayName("NimbusTokenIssuer - Unit Test")
class NimbusTokenIssuerUnitTest {

    private final ECKey key = newKey();
    private final NimbusTokenIssuer issuer = new NimbusTokenIssuer(JwtKeySet.of(key, null), settings(), clockAt(NOW));

    @Test
    @DisplayName("Should sign the access token with ES256, kid and at+jwt type")
    void shouldSetHeader_whenIssuingAccessToken() throws Exception {
        IssuedToken token = issuer.issueAccess(UUID.randomUUID(), Role.ADMIN, sessionCreatedAt(NOW));

        SignedJWT jwt = SignedJWT.parse(token.value());

        assertEquals(JWSAlgorithm.ES256, jwt.getHeader().getAlgorithm());
        assertEquals(key.getKeyID(), jwt.getHeader().getKeyID());
        assertEquals("at+jwt", jwt.getHeader().getType().getType());
        assertTrue(jwt.verify(new ECDSAVerifier(key.toPublicJWK())));
    }

    @Test
    @DisplayName("Should carry the expected claims in the access token")
    void shouldSetClaims_whenIssuingAccessToken() throws Exception {
        UUID userId = UUID.randomUUID();
        Session session = sessionCreatedAt(NOW);

        JWTClaimsSet claims = SignedJWT.parse(
                        issuer.issueAccess(userId, Role.OPERATOR, session).value())
                .getJWTClaimsSet();

        assertEquals(userId.toString(), claims.getSubject());
        assertEquals("OPERATOR", claims.getStringClaim("role"));
        assertEquals(session.getId().toString(), claims.getStringClaim("sid"));
        assertEquals("library-express", claims.getIssuer());
        assertEquals(List.of("library-express-api"), claims.getAudience());
        assertEquals(NOW, claims.getIssueTime().toInstant());
        assertEquals(
                NOW.plus(Duration.ofMinutes(60)), claims.getExpirationTime().toInstant());
    }

    @Test
    @DisplayName("Should issue a refresh token bound to the session, without subject or role")
    void shouldSetClaims_whenIssuingRefreshToken() throws Exception {
        Session session = sessionCreatedAt(NOW);

        SignedJWT jwt = SignedJWT.parse(issuer.issueRefresh(session).value());

        assertEquals("refresh+jwt", jwt.getHeader().getType().getType());
        assertEquals(session.getId().toString(), jwt.getJWTClaimsSet().getStringClaim("sid"));
        assertEquals(List.of("library-express-auth"), jwt.getJWTClaimsSet().getAudience());
        assertNull(jwt.getJWTClaimsSet().getSubject());
        assertNull(jwt.getJWTClaimsSet().getClaim("role"));
    }

    @Test
    @DisplayName("Should issue an activation token with its own type, audience, and session deadline")
    void shouldSetActivationClaims_whenIssuingActivationToken() throws Exception {
        Session session = Session.createActivation(UUID.randomUUID(), clockAt(NOW));

        SignedJWT jwt = SignedJWT.parse(issuer.issueActivation(session).value());
        JWTClaimsSet claims = jwt.getJWTClaimsSet();

        assertEquals("activation+jwt", jwt.getHeader().getType().getType());
        assertEquals(session.getId().toString(), claims.getStringClaim("sid"));
        assertEquals(List.of("library-express-activation"), claims.getAudience());
        assertEquals(session.getExpiresAt(), claims.getExpirationTime().toInstant());
    }

    @Test
    @DisplayName("Should never exceed the session deadline")
    void shouldCapExpiry_whenSessionEndsBeforeTokenLifetime() throws Exception {
        // Session created 11h40m ago => 20 minutes left.
        Session session = sessionCreatedAt(NOW.minus(Duration.ofHours(12)).plus(Duration.ofMinutes(20)));

        JWTClaimsSet access = SignedJWT.parse(issuer.issueAccess(UUID.randomUUID(), Role.ADMIN, session)
                        .value())
                .getJWTClaimsSet();
        JWTClaimsSet refresh =
                SignedJWT.parse(issuer.issueRefresh(session).value()).getJWTClaimsSet();

        assertEquals(session.getExpiresAt(), access.getExpirationTime().toInstant());
        assertEquals(session.getExpiresAt(), refresh.getExpirationTime().toInstant());
    }

    @Test
    @DisplayName("Should refuse to issue tokens for an expired session")
    void shouldFail_whenSessionHasExpired() {
        Session expired = sessionCreatedAt(NOW.minus(Duration.ofHours(13)));

        assertThrows(IllegalStateException.class, () -> issuer.issueAccess(UUID.randomUUID(), Role.ADMIN, expired));
        assertThrows(IllegalStateException.class, () -> issuer.issueRefresh(expired));
    }
}
