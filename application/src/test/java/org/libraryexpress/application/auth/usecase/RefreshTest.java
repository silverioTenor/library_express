package org.libraryexpress.application.auth.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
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
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.auth.AuthUserLookup;
import org.libraryexpress.application.auth.dto.request.RefreshDTO;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.user.enums.Role;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("Refresh")
class RefreshTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final UUID SESSION_ID = UUID.randomUUID();

    @Mock
    private TokenVerifier tokenVerifier;

    @Mock
    private TokenIssuer tokenIssuer;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private AuthUserLookup authUserLookup;

    @Test
    @DisplayName("Should issue new tokens bound to the existing session deadline")
    void shouldIssueNewPair_whenRefreshTokenAndSessionAreActive() {
        Session session = Session.create(UUID.randomUUID(), Clock.fixed(NOW, ZoneOffset.UTC));
        AuthUser user = new AuthUser(UUID.randomUUID(), "Operator", "operator@example.com", Role.OPERATOR, SESSION_ID);
        when(tokenVerifier.verifyRefresh("refresh-token")).thenReturn(SESSION_ID);
        when(sessionRepository.getActiveAuthSession(SESSION_ID, NOW)).thenReturn(Optional.of(session));
        when(authUserLookup.findActiveBySession(SESSION_ID, NOW)).thenReturn(Optional.of(user));
        when(tokenIssuer.issueAccess(user.id(), user.role(), session))
                .thenReturn(new IssuedToken("new-access", NOW.plusSeconds(3600)));
        when(tokenIssuer.issueRefresh(session)).thenReturn(new IssuedToken("new-refresh", session.getExpiresAt()));
        Refresh useCase = new Refresh(
                tokenVerifier, tokenIssuer, sessionRepository, authUserLookup, Clock.fixed(NOW, ZoneOffset.UTC));

        var result = useCase.execute(new RefreshDTO("refresh-token"));

        assertEquals("new-access", result.accessToken());
        assertEquals("new-refresh", result.refreshToken());
        assertEquals(3600, result.expiresIn());
        ArgumentCaptor<Session> sessionCaptor = ArgumentCaptor.forClass(Session.class);
        verify(tokenIssuer).issueAccess(eq(user.id()), eq(Role.OPERATOR), sessionCaptor.capture());
        assertEquals(session.getId(), sessionCaptor.getValue().getId());
        assertEquals(session.getExpiresAt(), sessionCaptor.getValue().getExpiresAt());
    }
}
