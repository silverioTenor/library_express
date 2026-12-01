package org.libraryexpress.application.auth.usecase;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.libraryexpress.application.auth.dto.request.ActivateAccountDTO;
import org.libraryexpress.domain.auth.InvalidActivationTokenException;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.user.repository.UserRepository;

public final class ActivateAccount {

    private final TokenVerifier tokenVerifier;
    private final SessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TransactionManager transactionManager;
    private final Clock clock;

    public ActivateAccount(
            TokenVerifier tokenVerifier,
            SessionRepository sessionRepository,
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            TransactionManager transactionManager,
            Clock clock) {
        this.tokenVerifier = tokenVerifier;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.transactionManager = transactionManager;
        this.clock = clock;
    }

    public void execute(ActivateAccountDTO request) {
        UUID sessionId = verifyToken(request.token());
        PasswordHash passwordHash = Identity.createPasswordHash(passwordHasher, request.password());
        transactionManager.execute(() -> consumeAndActivate(sessionId, passwordHash));
    }

    private void consumeAndActivate(UUID sessionId, PasswordHash passwordHash) {
        Optional<UUID> identityId = sessionRepository.consumeActivation(sessionId, clock.instant());
        if (identityId.isEmpty() || !userRepository.activate(identityId.get(), passwordHash)) {
            throw new InvalidActivationTokenException();
        }

        sessionRepository.revoke(identityId.get(), clock.instant());
    }

    private UUID verifyToken(String token) {
        try {
            return tokenVerifier.verifyActivation(token);
        } catch (InvalidCredentialsException exception) {
            throw new InvalidActivationTokenException();
        }
    }
}
