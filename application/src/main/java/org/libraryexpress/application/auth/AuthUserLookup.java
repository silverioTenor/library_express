package org.libraryexpress.application.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AuthUserLookup {

    Optional<AuthUser> findActiveBySession(UUID sessionId, Instant now);
}
