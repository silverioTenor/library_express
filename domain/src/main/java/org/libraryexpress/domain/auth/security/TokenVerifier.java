package org.libraryexpress.domain.auth.security;

import java.util.UUID;

public interface TokenVerifier {

    AccessClaims verifyAccess(String token);

    /** @return the session id (sid) carried by a valid refresh token. */
    UUID verifyRefresh(String token);

    UUID verifyActivation(String token);
}
