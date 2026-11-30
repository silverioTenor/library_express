package org.libraryexpress.infrastructure.security.jwt;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import java.text.ParseException;
import java.util.Set;
import java.util.UUID;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.infrastructure.config.JacksonConfig;

/**
 * Builds the key set from the JWT_SECRET value: {"current": <EC JWK with private part>, "previous": <EC JWK|null>}.
 * When absent, an ephemeral pair is generated only in development/test; any other environment aborts startup.
 */
public final class JwtKeySetLoader {

    private static final CustomLogger LOG = CustomLoggerFactory.getLogger(JwtKeySetLoader.class);
    private static final Set<String> LOCAL_ENVIRONMENTS = Set.of("development", "test");
    private static final ObjectMapper MAPPER = JacksonConfig.mapper();

    private JwtKeySetLoader() {}

    public static JwtKeySet load(String rawKeySet, String appEnv) {
        if (rawKeySet != null && !rawKeySet.isBlank()) {
            return parse(rawKeySet);
        }

        if (appEnv != null && LOCAL_ENVIRONMENTS.contains(appEnv.strip())) {
            LOG.warn("JWT_SECRET is not set. Generating an ephemeral ES256 key pair; tokens die with this process.");
            return JwtKeySet.of(generateEphemeralKey(), null);
        }

        throw new IllegalStateException(
                "Fatal Boot Error: JWT_SECRET is mandatory when APP_ENV is not development or test.");
    }

    private static JwtKeySet parse(String raw) {
        JsonNode root;
        try {
            root = MAPPER.readTree(raw);
        } catch (JsonProcessingException e) {
            throw invalid("the value is not valid JSON");
        }

        ECKey current = parseKey(root.get("current"), "current");
        if (!current.isPrivate()) {
            throw invalid("current must contain the private part");
        }

        JsonNode previousNode = root.get("previous");
        ECKey previous = (previousNode == null || previousNode.isNull()) ? null : parseKey(previousNode, "previous");
        if (previous != null && previous.getKeyID().equals(current.getKeyID())) {
            throw invalid("previous must have a different kid than current");
        }

        return JwtKeySet.of(current, previous);
    }

    private static ECKey parseKey(JsonNode node, String name) {
        if (node == null || !node.isObject()) {
            throw invalid(name + " must be a JWK object");
        }

        ECKey key;
        try {
            key = ECKey.parse(node.toString());
        } catch (ParseException | IllegalArgumentException e) {
            throw invalid(name + " is not a valid EC JWK");
        }

        if (!Curve.P_256.equals(key.getCurve())) {
            throw invalid(name + " must use the P-256 curve");
        }
        if (key.getKeyID() == null || key.getKeyID().isBlank()) {
            throw invalid(name + " must have a kid");
        }
        return key;
    }

    private static ECKey generateEphemeralKey() {
        try {
            return new ECKeyGenerator(Curve.P_256)
                    .keyID(UUID.randomUUID().toString())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.ES256)
                    .generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("Fatal Boot Error: unable to generate an ephemeral JWT key pair.", e);
        }
    }

    private static IllegalStateException invalid(String reason) {
        return new IllegalStateException("Fatal Boot Error: JWT_SECRET is invalid: " + reason + ".");
    }
}
