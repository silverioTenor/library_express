package org.libraryexpress.infrastructure.security.jwt;

import static org.junit.jupiter.api.Assertions.*;
import static org.libraryexpress.infrastructure.security.jwt.JwtTestFixtures.newKey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.infrastructure.UnitTest;

@UnitTest
@DisplayName("JwtKeyLoader - Unit Test")
public class JwtKeyLoaderUnitTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static String raw(ECKey current, ECKey previous) {
        return "{\"current\":" + current.toJSONString() + ",\"previous\":"
                + (previous == null ? "null" : previous.toPublicJWK().toJSONString()) + "}";
    }

    @Test
    @DisplayName("Should load a key set without previous key")
    void shouldLoad_whenOnlyCurrentIsPresent() throws Exception {
        ECKey current = newKey();

        JwtKeySet keySet = JwtKeySetLoader.load(raw(current, null), "prod");

        assertEquals(1, keySet.publicKeys().size());
        assertEquals(current.getKeyID(), keySet.signingKey().getKeyID());
    }

    @Test
    @DisplayName("Should publish current and previous public keys and no private material")
    void shouldPublishOnlyPublicKeys_whenPreviousIsPresent() throws Exception {
        ECKey current = newKey();
        ECKey previous = newKey();

        JwtKeySet keySet = JwtKeySetLoader.load(raw(current, previous), "prod");
        String jwks = MAPPER.writeValueAsString(keySet.publicJwks());

        assertTrue(jwks.contains(current.getKeyID()));
        assertTrue(jwks.contains(previous.getKeyID()));
        assertFalse(jwks.contains("\"d\""));
    }

    @Test
    @DisplayName("Should accept a previous key that only has the public part")
    void shouldLoad_whenPreviousIsPublicOnly() {
        ECKey previous = newKey();

        JwtKeySet keySet = JwtKeySetLoader.load(raw(newKey(), previous), "prod");

        assertEquals(2, keySet.publicKeys().size());
    }

    @Test
    @DisplayName("Should reject a current key without the private part")
    void shouldReject_whenCurrentIsPublicOnly() {
        String raw = "{\"current\":" + newKey().toPublicJWK().toJSONString() + ",\"previous\":null}";

        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(raw, "prod"));
    }

    @Test
    @DisplayName("Should reject a curve other than P-256")
    void shouldReject_whenCurveIsNotP256() {
        ECKey p384 = newKey(Curve.P_384, JWSAlgorithm.ES384);

        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(raw(p384, null), "prod"));
    }

    @Test
    @DisplayName("Should reject a key without kid")
    void shouldReject_whenKidIsMissing() throws Exception {
        ECKey noKid = new ECKeyGenerator(Curve.P_256).keyUse(KeyUse.SIGNATURE).generate();

        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(raw(noKid, null), "prod"));
    }

    @Test
    @DisplayName("Should reject a previous key with the same kid as the current")
    void shouldReject_whenKidsAreEqual() {
        ECKey current = newKey();

        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(raw(current, current), "prod"));
    }

    @Test
    @DisplayName("Should reject invalid JSON without echoing its content")
    void shouldReject_whenJsonIsInvalid() {
        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load("not-json-secret", "prod"));

        assertFalse(thrown.getMessage().contains("not-json-secret"));
    }

    @Test
    @DisplayName("Should abort startup when absent outside development and test")
    void shouldAbort_whenAbsentInNonLocalEnvironments() {
        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(null, "prod"));
        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load("  ", "staging"));
        assertThrows(IllegalStateException.class, () -> JwtKeySetLoader.load(null, null));
    }

    @Test
    @DisplayName("Should generate a different ephemeral key pair in development and test")
    void shouldGenerateEphemeralKey_whenAbsentInLocalEnvironments() {
        JwtKeySet first = JwtKeySetLoader.load(null, "development");
        JwtKeySet second = JwtKeySetLoader.load(null, "test");

        assertTrue(first.signingKey().isPrivate());
        assertNotEquals(first.signingKey().getKeyID(), second.signingKey().getKeyID());
    }
}
