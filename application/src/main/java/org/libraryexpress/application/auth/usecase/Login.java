package org.libraryexpress.application.auth.usecase;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.libraryexpress.application.auth.dto.request.LoginDTO;
import org.libraryexpress.application.auth.dto.response.AuthTokenDTO;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.core.logging.CustomLogger;
import org.libraryexpress.domain.core.logging.CustomLoggerFactory;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.repository.UserRepository;

public class Login {

    private static final CustomLogger LOG = CustomLoggerFactory.getLogger(Login.class);

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final PasswordHasher passwordHasher;
    private final PasswordHash dummyPasswordHash;
    private final TokenIssuer tokenIssuer;
    private final TransactionManager transaction;
    private final Clock clock;

    public Login(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            PasswordHasher passwordHasher,
            PasswordHash dummyPasswordHash,
            TokenIssuer tokenIssuer,
            TransactionManager transaction,
            Clock clock) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordHasher = passwordHasher;
        this.dummyPasswordHash = dummyPasswordHash;
        this.tokenIssuer = tokenIssuer;
        this.transaction = transaction;
        this.clock = clock;
    }

    public AuthTokenDTO execute(LoginDTO loginDto) {
        Optional<User> foundUser = userRepository.getByEmail(loginDto.email());

        if (foundUser.isEmpty()) {
            passwordMatches(dummyPasswordHash, loginDto.password());
            logRefusal(null, false);
            throw new InvalidCredentialsException();
        }

        boolean canAuthenticate = foundUser.get().getIdentity().canAuthenticate();

        PasswordHash storedHash = canAuthenticate ? storedHashOf(foundUser.get()) : dummyPasswordHash;

        // Always verified, outside any transaction, so every refusal costs the same as a real attempt.
        boolean matches = passwordMatches(storedHash, loginDto.password());

        if (!canAuthenticate || !matches) {
            logRefusal(foundUser.orElse(null), canAuthenticate);
            throw new InvalidCredentialsException();
        }

        User user = foundUser.get();
        upgradeHashIfOutdated(user.getIdentity().getId(), loginDto.password(), storedHash);

        AuthTokenDTO tokens = openSession(user);
        LOG.info("Login succeeded for user {}.", user.getId());
        return tokens;
    }

    private static PasswordHash storedHashOf(User user) {
        return user.getIdentity().getPasswordHash().orElseThrow();
    }

    /** A password outside the policy can never match, so it is refused like any other wrong password. */
    private boolean passwordMatches(PasswordHash storedPassword, String inputPassword) {
        try {
            return Identity.verifyPassword(passwordHasher, storedPassword, inputPassword);
        } catch (InvalidArgumentException e) {
            return false;
        }
    }

    /** Best effort: a failed rehash is only logged and never blocks the login. */
    private void upgradeHashIfOutdated(UUID identityId, String password, PasswordHash current) {
        if (!passwordHasher.needsRehash(current)) return;

        try {
            PasswordHash upgraded = Identity.createPasswordHash(passwordHasher, password);
            transaction.execute(() -> userRepository.updatePassword(identityId, upgraded));
        } catch (RuntimeException e) {
            LOG.warn("Password rehash skipped for identity {}: {}", identityId, e.getMessage());
        }
    }

    /** Ends the previous session, opens the new one and signs its tokens, all in one transaction. */
    private AuthTokenDTO openSession(User user) {
        UUID identityId = user.getIdentity().getId();
        Session session = Session.create(identityId, clock);

        return transaction.execute(() -> {
            sessionRepository.revoke(identityId, clock.instant());
            sessionRepository.create(session);

            IssuedToken access = tokenIssuer.issueAccess(user.getId(), user.getRole(), session);
            IssuedToken refresh = tokenIssuer.issueRefresh(session);
            long expiresIn =
                    Duration.between(clock.instant(), access.expiresAt()).toSeconds();

            return AuthTokenDTO.bearer(access.value(), refresh.value(), expiresIn);
        });
    }

    private void logRefusal(User user, boolean canAuthenticate) {
        if (user == null) {
            LOG.warn("Login refused: unknown account.");
        } else if (!canAuthenticate) {
            LOG.warn(
                    "Login refused: identity {} cannot authenticate (status {}).",
                    user.getIdentity().getId(),
                    user.getIdentity().getStatus());
        } else {
            LOG.warn(
                    "Login refused: wrong password for identity {}.",
                    user.getIdentity().getId());
        }
    }
}
