package org.libraryexpress.application.auth;

import java.util.UUID;
import org.libraryexpress.domain.user.enums.Role;

public record AuthUser(UUID id, String name, String email, Role role, UUID sessionId) {

    public AuthUser {
        if (id == null || name == null || email == null || role == null || sessionId == null) {
            throw new IllegalArgumentException("Authenticated user fields must not be null.");
        }
    }
}
