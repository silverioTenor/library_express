package org.libraryexpress.application.auth.usecase;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.application.auth.dto.request.ActivateAccountDTO;
import org.libraryexpress.application.support.PassthroughTransactionManager;
import org.libraryexpress.domain.auth.InvalidActivationTokenException;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.user.repository.UserRepository;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("ActivateAccount")
class ActivateAccountTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final UUID SESSION_ID = UUID.randomUUID();
    private static final UUID IDENTITY_ID = UUID.randomUUID();

    @Mock
    private TokenVerifier tokenVerifier;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private ActivateAccount useCase() {
        return new ActivateAccount(
                tokenVerifier,
                sessionRepository,
                userRepository,
                passwordHasher,
                new PassthroughTransactionManager(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Should consume the activation token and activate the identity with a valid password")
    void shouldActivateIdentity_whenTokenAndPasswordAreValid() {
        when(tokenVerifier.verifyActivation("valid-token")).thenReturn(SESSION_ID);
        when(sessionRepository.consumeActivation(SESSION_ID, NOW)).thenReturn(Optional.of(IDENTITY_ID));
        when(passwordHasher.hash(any())).thenReturn(PasswordHash.of("$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA"));
        when(userRepository.activate(eq(IDENTITY_ID), any())).thenReturn(true);

        useCase().execute(new ActivateAccountDTO("valid-token", "N0tCommon-LongPassword!2026"));

        verify(sessionRepository).consumeActivation(SESSION_ID, NOW);
        verify(userRepository).activate(eq(IDENTITY_ID), any());
        verify(sessionRepository).revoke(IDENTITY_ID, NOW);
    }

    @Test
    @DisplayName("Should reject a weak password without consuming the activation token")
    void shouldLeaveTokenUnconsumed_whenPasswordViolatesPolicy() {
        when(tokenVerifier.verifyActivation("valid-token")).thenReturn(SESSION_ID);

        assertThrows(
                InvalidArgumentException.class, () -> useCase().execute(new ActivateAccountDTO("valid-token", "weak")));

        verify(sessionRepository, never()).consumeActivation(any(), any());
    }

    @Test
    @DisplayName("Should return a single invalid-token error when token verification fails")
    void shouldRejectToken_whenVerifierRejectsActivationToken() {
        when(tokenVerifier.verifyActivation("invalid-token")).thenThrow(new InvalidCredentialsException());

        assertThrows(
                InvalidActivationTokenException.class,
                () -> useCase().execute(new ActivateAccountDTO("invalid-token", "N0tCommon-LongPassword!2026")));
    }
}
