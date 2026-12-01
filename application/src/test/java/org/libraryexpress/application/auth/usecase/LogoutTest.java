package org.libraryexpress.application.auth.usecase;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.user.enums.Role;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("Logout")
class LogoutTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

    @Mock
    private SessionRepository sessionRepository;

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should revoke the current authentication session")
    void shouldRevokeSession_whenUserIsAuthenticated() {
        UUID sessionId = UUID.randomUUID();
        AuthContext.set(new AuthUser(UUID.randomUUID(), "Operator", "operator@example.com", Role.OPERATOR, sessionId));
        when(sessionRepository.revokeById(sessionId, NOW)).thenReturn(true);
        Logout useCase = new Logout(sessionRepository, Clock.fixed(NOW, ZoneOffset.UTC));

        useCase.execute();

        verify(sessionRepository).revokeById(sessionId, NOW);
    }

    @Test
    @DisplayName("Should reject logout when the current session is no longer active")
    void shouldRejectLogout_whenSessionCannotBeRevoked() {
        UUID sessionId = UUID.randomUUID();
        AuthContext.set(new AuthUser(UUID.randomUUID(), "Operator", "operator@example.com", Role.OPERATOR, sessionId));
        when(sessionRepository.revokeById(sessionId, NOW)).thenReturn(false);
        Logout useCase = new Logout(sessionRepository, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(InvalidCredentialsException.class, useCase::execute);
    }
}
