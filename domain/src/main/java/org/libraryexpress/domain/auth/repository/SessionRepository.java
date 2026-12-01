package org.libraryexpress.domain.auth.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.libraryexpress.domain.auth.entity.Session;

public interface SessionRepository {
    void create(Session session);

    void revoke(UUID identityId, Instant revokedAt);

    Optional<UUID> consumeActivation(UUID sessionId, Instant now);

    void revokeActivation(UUID identityId, Instant revokedAt);

    Optional<Session> getActiveAuthSession(UUID sessionId, Instant now);

    boolean revokeById(UUID sessionId, Instant revokedAt);
}
