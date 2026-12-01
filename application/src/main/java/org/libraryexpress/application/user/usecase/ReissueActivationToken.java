package org.libraryexpress.application.user.usecase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.user.dto.response.ActivationTokenDTO;
import org.libraryexpress.domain.auth.BlockedIdentityException;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.exception.UserNotFoundException;
import org.libraryexpress.domain.user.repository.UserRepository;

public final class ReissueActivationToken {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final TokenIssuer tokenIssuer;
    private final TransactionManager transactionManager;
    private final Clock clock;
    private final Duration activationTtl;

    public ReissueActivationToken(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            TokenIssuer tokenIssuer,
            TransactionManager transactionManager,
            Clock clock,
            Duration activationTtl) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.tokenIssuer = tokenIssuer;
        this.transactionManager = transactionManager;
        this.clock = clock;
        this.activationTtl = activationTtl;
    }

    public ActivationTokenDTO execute(UUID userId) {
        AuthUser actor = AuthContext.user();
        User target = userRepository.getById(userId).orElseThrow(UserNotFoundException::new);

        if (!actor.role().canCreate(target.getRole())) {
            throw new PermissionDeniedException();
        }
        ensureEligibleForActivation(target);

        Session newSession = Session.createActivation(target.getIdentity().getId(), clock, activationTtl);
        IssuedToken token = tokenIssuer.issueActivation(newSession);
        Instant revokedAt = clock.instant();

        transactionManager.execute(() -> {
            sessionRepository.revokeActivation(target.getIdentity().getId(), revokedAt);
            sessionRepository.create(newSession);
        });

        return new ActivationTokenDTO(target.getId(), token.value(), newSession.getExpiresAt());
    }

    private static void ensureEligibleForActivation(User target) {
        if (target.getIdentity().getStatus() == IdentityStatus.BLOCKED) {
            throw new BlockedIdentityException();
        }
        if (target.getIdentity().getStatus() != IdentityStatus.PENDING_ACTIVATION
                && target.getIdentity().getStatus() != IdentityStatus.ACTIVE) {
            throw new BlockedIdentityException();
        }
    }
}
