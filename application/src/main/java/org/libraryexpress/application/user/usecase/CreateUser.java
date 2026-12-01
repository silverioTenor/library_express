package org.libraryexpress.application.user.usecase;

import java.time.Clock;
import java.time.Duration;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.user.dto.request.CreateUserDTO;
import org.libraryexpress.application.user.dto.response.ActivationTokenDTO;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.repository.UserRepository;

public final class CreateUser {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final TokenIssuer tokenIssuer;
    private final TransactionManager transactionManager;
    private final Clock clock;
    private final Duration activationTtl;

    public CreateUser(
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

    public ActivationTokenDTO execute(CreateUserDTO request) {
        AuthUser actor = AuthContext.user();
        if (!actor.role().canCreate(request.role())) {
            throw new PermissionDeniedException();
        }

        Identity identity = Identity.createPending(request.email());
        User user = User.create(request.name(), request.role(), identity, actor.id());
        Session activationSession = Session.createActivation(identity.getId(), clock, activationTtl);
        IssuedToken activationToken = tokenIssuer.issueActivation(activationSession);

        transactionManager.execute(() -> {
            userRepository.create(user);
            sessionRepository.create(activationSession);
        });

        return new ActivationTokenDTO(user.getId(), activationToken.value(), activationSession.getExpiresAt());
    }
}
