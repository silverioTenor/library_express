package org.libraryexpress.application.auth.usecase;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.auth.AuthUserLookup;
import org.libraryexpress.application.auth.dto.request.RefreshDTO;
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;

public final class Refresh {

    private final TokenVerifier tokenVerifier;
    private final TokenIssuer tokenIssuer;
    private final SessionRepository sessionRepository;
    private final AuthUserLookup authUserLookup;
    private final Clock clock;

    public Refresh(
            TokenVerifier tokenVerifier,
            TokenIssuer tokenIssuer,
            SessionRepository sessionRepository,
            AuthUserLookup authUserLookup,
            Clock clock) {
        this.tokenVerifier = tokenVerifier;
        this.tokenIssuer = tokenIssuer;
        this.sessionRepository = sessionRepository;
        this.authUserLookup = authUserLookup;
        this.clock = clock;
    }

    public AuthTokenDTO execute(RefreshDTO request) {
        UUID sessionId = tokenVerifier.verifyRefresh(request.refreshToken());
        Session session = sessionRepository
                .getActiveAuthSession(sessionId, clock.instant())
                .orElseThrow(InvalidCredentialsException::new);
        AuthUser user = authUserLookup
                .findActiveBySession(sessionId, clock.instant())
                .orElseThrow(InvalidCredentialsException::new);

        IssuedToken accessToken = tokenIssuer.issueAccess(user.id(), user.role(), session);
        IssuedToken refreshToken = tokenIssuer.issueRefresh(session);
        long expiresIn =
                Duration.between(clock.instant(), accessToken.expiresAt()).toSeconds();

        return AuthTokenDTO.bearer(accessToken.value(), refreshToken.value(), expiresIn);
    }
}
