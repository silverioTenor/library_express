package org.libraryexpress.domain.auth.repository;

import java.time.Instant;
import java.util.UUID;
import org.libraryexpress.domain.auth.entity.Session;

public interface SessionRepository {
    void create(Session session);

    void revoke(UUID identityId, Instant revokedAt);
}
