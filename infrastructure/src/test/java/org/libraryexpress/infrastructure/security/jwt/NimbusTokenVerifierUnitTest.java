package org.libraryexpress.infrastructure.security.jwt;

import static org.junit.jupiter.api.Assertions.*;
import static org.libraryexpress.infrastructure.security.jwt.JwtTestFixtures.*;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.security.AccessClaims;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.infrastructure.UnitTest;

@UnitTest
@DisplayName("NimbusTokenVerifier Unit Test")
class NimbusTokenVerifierUnitTest {

    private final ECKey key = newKey();
    private final JwtKeySet keySet = JwtKeySet.of(key, null);
    private final NimbusTokenIssuer issuer = new NimbusTokenIssuer(keySet, settings(), clockAt(NOW));
    private final NimbusTokenVerifier verifier = new NimbusTokenVerifier(keySet, settings(), clockAt(NOW));

    private final UUID userId = UUID.randomUUID();
    private final Session session = sessionCreatedAt(NOW);

    private void assertRejectedAsAccess(String token) {
        assertThrows(InvalidCredentialsException.class, () -> verifier.verifyAccess(token));
    }

    @Test
    @DisplayName("Should verify an access token and expose its claims")
    void shouldReturnClaims_whenAccessTokenIsValid() {
        AccessClaims claims = verifier.verifyAccess(
                issuer.issueAccess(userId, Role.SUPERVISOR, session).value());

        assertEquals(userId, claims.userId());
        assertEquals(Role.SUPERVISOR, claims.role());
        assertEquals(session.getId(), claims.sessionId());
    }

    @Test
    @DisplayName("Should verify a refresh token and expose its session id")
    void shouldReturnSessionId_whenRefreshTokenIsValid() {
        assertEquals(
                session.getId(),
                verifier.verifyRefresh(issuer.issueRefresh(session).value()));
    }

    @Test
    @DisplayName("Should verify an activation token and return its session identifier")
    void shouldReturnSessionId_whenActivationTokenIsValid() {
        Session activationSession = Session.createActivation(UUID.randomUUID(), clockAt(NOW));

        assertEquals(
                activationSession.getId(),
                verifier.verifyActivation(
                        issuer.issueActivation(activationSession).value()));
    }

    @Test
    @DisplayName("Should reject tokens of another type")
    void shouldReject_whenTokenTypeIsSwapped() {
        String access = issuer.issueAccess(userId, Role.ADMIN, session).value();
        String refresh = issuer.issueRefresh(session).value();
        Session activationSession = Session.createActivation(UUID.randomUUID(), clockAt(NOW));
        String activation = issuer.issueActivation(activationSession).value();

        assertRejectedAsAccess(refresh);
        assertRejectedAsAccess(activation);
        assertThrows(InvalidCredentialsException.class, () -> verifier.verifyRefresh(access));
        assertThrows(InvalidCredentialsException.class, () -> verifier.verifyRefresh(activation));
        assertThrows(InvalidCredentialsException.class, () -> verifier.verifyActivation(access));
        assertThrows(InvalidCredentialsException.class, () -> verifier.verifyActivation(refresh));
    }

    @Test
    @DisplayName("Should reject a tampered payload")
    void shouldReject_whenPayloadIsTampered() {
        String[] parts = issuer.issueAccess(userId, Role.ADMIN, session).value().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("\"ADMIN\"", "\"SA\"");
        String forged = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        assertRejectedAsAccess(forged);
    }

    @Test
    @DisplayName("Should reject a signature taken from another token")
    void shouldReject_whenSignatureBelongsToAnotherToken() {
        String[] first = issuer.issueAccess(userId, Role.ADMIN, session).value().split("\\.");
        String[] second = issuer.issueAccess(UUID.randomUUID(), Role.ADMIN, sessionCreatedAt(NOW))
                .value()
                .split("\\.");

        assertRejectedAsAccess(first[0] + "." + first[1] + "." + second[2]);
    }

    @Test
    @DisplayName("Should reject an unsecured token (alg none)")
    void shouldReject_whenAlgorithmIsNone() {
        String token = new PlainJWT(accessClaims(userId, session.getId()).build()).serialize();

        assertRejectedAsAccess(token);
    }

    @Test
    @DisplayName("Should reject an HMAC token (algorithm confusion)")
    void shouldReject_whenAlgorithmIsHmac() throws Exception {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.HS256)
                .keyID(key.getKeyID())
                .type(new JOSEObjectType("at+jwt"))
                .build();
        SignedJWT jwt =
                new SignedJWT(header, accessClaims(userId, session.getId()).build());
        jwt.sign(new MACSigner(secret));

        assertRejectedAsAccess(jwt.serialize());
    }

    @Test
    @DisplayName("Should reject another ECDSA algorithm")
    void shouldReject_whenAlgorithmIsEs384() {
        ECKey p384 = newKey(Curve.P_384, JWSAlgorithm.ES384);
        String token = sign(
                p384,
                JWSAlgorithm.ES384,
                "at+jwt",
                accessClaims(userId, session.getId()).build());

        assertRejectedAsAccess(token);
    }

    @Test
    @DisplayName("Should reject a token signed by an unknown key")
    void shouldReject_whenKeyIsUnknown() {
        String token = sign(
                newKey(),
                JWSAlgorithm.ES256,
                "at+jwt",
                accessClaims(userId, session.getId()).build());

        assertRejectedAsAccess(token);
    }

    @Test
    @DisplayName("Should accept a token signed with the previous key during rotation")
    void shouldAccept_whenSignedWithPreviousKey() {
        ECKey oldKey = newKey();
        String token = new NimbusTokenIssuer(JwtKeySet.of(oldKey, null), settings(), clockAt(NOW))
                .issueAccess(userId, Role.ADMIN, session)
                .value();
        NimbusTokenVerifier rotated = new NimbusTokenVerifier(JwtKeySet.of(newKey(), oldKey), settings(), clockAt(NOW));

        assertEquals(userId, rotated.verifyAccess(token).userId());
    }

    @Test
    @DisplayName("Should reject a token of the old key once it leaves the key set")
    void shouldReject_whenPreviousKeyWasRemoved() {
        ECKey oldKey = newKey();
        String token = new NimbusTokenIssuer(JwtKeySet.of(oldKey, null), settings(), clockAt(NOW))
                .issueAccess(userId, Role.ADMIN, session)
                .value();
        NimbusTokenVerifier rotated = new NimbusTokenVerifier(JwtKeySet.of(newKey(), null), settings(), clockAt(NOW));

        assertThrows(InvalidCredentialsException.class, () -> rotated.verifyAccess(token));
    }

    @Test
    @DisplayName("Should reject a wrong issuer or audience")
    void shouldReject_whenIssuerOrAudienceDiffer() {
        String token = issuer.issueAccess(userId, Role.ADMIN, session).value();
        var otherIssuer = new JwtSettings(
                "other", "library-express-api", "library-express-auth", Duration.ofMinutes(60), Duration.ofMinutes(60));
        var otherAudience = new JwtSettings(
                "library-express", "other-api", "library-express-auth", Duration.ofMinutes(60), Duration.ofMinutes(60));

        assertThrows(
                InvalidCredentialsException.class,
                () -> new NimbusTokenVerifier(keySet, otherIssuer, clockAt(NOW)).verifyAccess(token));
        assertThrows(
                InvalidCredentialsException.class,
                () -> new NimbusTokenVerifier(keySet, otherAudience, clockAt(NOW)).verifyAccess(token));
    }

    @Test
    @DisplayName("Should be valid until the instant before expiry and invalid from the expiry instant")
    void shouldHonorExpiryBoundary() {
        String token = issuer.issueAccess(userId, Role.ADMIN, session).value();
        Instant expiry = NOW.plus(Duration.ofMinutes(60));

        assertEquals(
                userId,
                new NimbusTokenVerifier(keySet, settings(), clockAt(expiry.minusSeconds(1)))
                        .verifyAccess(token)
                        .userId());
        assertThrows(
                InvalidCredentialsException.class,
                () -> new NimbusTokenVerifier(keySet, settings(), clockAt(expiry)).verifyAccess(token));
        assertThrows(
                InvalidCredentialsException.class,
                () -> new NimbusTokenVerifier(keySet, settings(), clockAt(expiry.plusSeconds(1))).verifyAccess(token));
    }

    @Test
    @DisplayName("Should reject a token missing a mandatory claim")
    void shouldReject_whenSessionIdIsMissing() {
        JWTClaimsSet claims = new JWTClaimsSet.Builder(
                        accessClaims(userId, session.getId()).build())
                .claim("sid", null)
                .build();

        assertRejectedAsAccess(sign(key, JWSAlgorithm.ES256, "at+jwt", claims));
    }

    @Test
    @DisplayName("Should reject a subject that is not a UUID or an unknown role")
    void shouldReject_whenClaimsAreMalformed() {
        JWTClaimsSet badSubject =
                accessClaims(userId, session.getId()).subject("not-a-uuid").build();
        JWTClaimsSet badRole =
                accessClaims(userId, session.getId()).claim("role", "ROOT").build();

        assertRejectedAsAccess(sign(key, JWSAlgorithm.ES256, "at+jwt", badSubject));
        assertRejectedAsAccess(sign(key, JWSAlgorithm.ES256, "at+jwt", badRole));
    }

    @Test
    @DisplayName("Should reject null, blank and garbage input")
    void shouldReject_whenInputIsNotAToken() {
        assertRejectedAsAccess(null);
        assertRejectedAsAccess("   ");
        assertRejectedAsAccess("garbage");
        assertRejectedAsAccess("a.b.c");
    }
}
