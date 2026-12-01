package org.libraryexpress.application.auth.usecase;

import java.time.Clock;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;

public final class Logout {

    private final SessionRepository sessionRepository;
    private final Clock clock;

    public Logout(SessionRepository sessionRepository, Clock clock) {
        this.sessionRepository = sessionRepository;
        this.clock = clock;
    }

    public void execute() {
        var authenticatedUser = AuthContext.user();
        boolean revoked = sessionRepository.revokeById(authenticatedUser.sessionId(), clock.instant());

        if (!revoked) {
            throw new InvalidCredentialsException();
        }
    }
}
