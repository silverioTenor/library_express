package org.libraryexpress.infrastructure.security.jwt;

import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Signing key (current) plus the previous public key, kept published during rotation. */
public final class JwtKeySet {

    private final ECKey current;
    private final List<JWK> publicKeys;
    private final Map<String, Object> publicJwks;

    private JwtKeySet(ECKey current, ECKey previous) {
        this.current = current;

        List<JWK> keys = new ArrayList<>();
        keys.add(current.toPublicJWK());
        if (previous != null) keys.add(previous.toPublicJWK());
        this.publicKeys = List.copyOf(keys);
        this.publicJwks = new JWKSet(publicKeys).toJSONObject(true);
    }

    public static JwtKeySet of(ECKey current, ECKey previous) {
        Objects.requireNonNull(current, "current");
        if (!current.isPrivate()) {
            throw new IllegalArgumentException("The current key must contain the private part.");
        }
        return new JwtKeySet(current, previous);
    }

    ECKey signingKey() {
        return current;
    }

    List<JWK> publicKeys() {
        return publicKeys;
    }

    /** JWKS document with public keys only. */
    public Map<String, Object> publicJwks() {
        return publicJwks;
    }
}
