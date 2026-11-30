package org.libraryexpress.domain.auth.security;

import java.time.Instant;
import java.util.Objects;

/** A signed token and the instant it expires. */
public record IssuedToken(String value, Instant expiresAt) {

    public IssuedToken {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    @Override
    public String toString() {
        return "IssuedToken[expiresAt=" + expiresAt + "]";
    }
}
