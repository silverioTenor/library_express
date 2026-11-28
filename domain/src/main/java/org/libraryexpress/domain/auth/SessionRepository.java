package org.libraryexpress.domain.auth;

import org.libraryexpress.domain.auth.entity.Session;

public interface SessionRepository {
    void create(Session session);
}
