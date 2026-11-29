package org.libraryexpress.domain.auth.security;

import java.util.Objects;
import java.util.UUID;
import org.libraryexpress.domain.user.enums.Role;

public record AccessClaims(UUID userId, Role role, UUID sessionId) {

    public AccessClaims {
        Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(userId, "Role is required");
        Objects.requireNonNull(userId, "sessionId is required");
    }
}
