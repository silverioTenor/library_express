package org.libraryexpress.infrastructure.api.guard;

import java.time.Clock;
import java.util.UUID;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.auth.AuthUserLookup;
import org.libraryexpress.domain.auth.security.AccessClaims;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;

public final class AuthenticationGuard implements Guard {

    private final TokenVerifier tokenVerifier;
    private final AuthUserLookup authUserLookup;
    private final Clock clock;

    public AuthenticationGuard(TokenVerifier tokenVerifier, AuthUserLookup authUserLookup, Clock clock) {
        this.tokenVerifier = tokenVerifier;
        this.authUserLookup = authUserLookup;
        this.clock = clock;
    }

    @Override
    public void check(HttpContextRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new InvalidCredentialsException();
        }

        String token = authorization.substring("Bearer ".length()).trim();
        AccessClaims claims = tokenVerifier.verifyAccess(token);
        UUID sessionId = claims.sessionId();
        AuthUser user = authUserLookup
                .findActiveBySession(sessionId, clock.instant())
                .filter(activeUser -> activeUser.id().equals(claims.userId()))
                .orElseThrow(InvalidCredentialsException::new);

        AuthContext.set(user);
    }
}
