package org.libraryexpress.domain.auth.security;

import java.util.UUID;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.user.enums.Role;

public interface TokenIssuer {

    IssuedToken issueAccess(UUID userId, Role role, Session session);

    IssuedToken issueRefresh(Session session);

    IssuedToken issueActivation(Session session);
}
