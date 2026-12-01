package org.libraryexpress.infrastructure.api.guard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.auth.AuthUserLookup;
import org.libraryexpress.domain.auth.security.AccessClaims;
import org.libraryexpress.domain.auth.security.TokenVerifier;
import org.libraryexpress.domain.core.exception.InvalidCredentialsException;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.infrastructure.UnitTest;
import org.libraryexpress.infrastructure.api.routing.HttpContextRequest;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticationGuard")
class AuthenticationGuardUnitTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

    @Mock
    private TokenVerifier tokenVerifier;

    @Mock
    private AuthUserLookup authUserLookup;

    @Mock
    private HttpContextRequest request;

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should populate the context from the database user and ignore the token role")
    void shouldUseDatabaseRole_whenAccessTokenIsValid() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        AuthUser user = new AuthUser(userId, "Administrator", "admin@example.com", Role.ADMIN, sessionId);
        when(request.getHeader("Authorization")).thenReturn("Bearer valid-token");
        when(tokenVerifier.verifyAccess("valid-token")).thenReturn(new AccessClaims(userId, Role.SA, sessionId));
        when(authUserLookup.findActiveBySession(sessionId, NOW)).thenReturn(Optional.of(user));
        AuthenticationGuard guard =
                new AuthenticationGuard(tokenVerifier, authUserLookup, Clock.fixed(NOW, ZoneOffset.UTC));

        guard.check(request);

        assertEquals(Role.ADMIN, AuthContext.user().role());
    }

    @Test
    @DisplayName("Should reject a missing authorization header")
    void shouldRejectRequest_whenAuthorizationHeaderIsMissing() {
        when(request.getHeader("Authorization")).thenReturn(null);
        AuthenticationGuard guard =
                new AuthenticationGuard(tokenVerifier, authUserLookup, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(InvalidCredentialsException.class, () -> guard.check(request));
    }

    @Test
    @DisplayName("Should reject a valid token when its session is revoked or expired")
    void shouldRejectRequest_whenSessionLookupFails() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        when(request.getHeader("Authorization")).thenReturn("Bearer valid-token");
        when(tokenVerifier.verifyAccess("valid-token")).thenReturn(new AccessClaims(userId, Role.ADMIN, sessionId));
        when(authUserLookup.findActiveBySession(sessionId, NOW)).thenReturn(Optional.empty());
        AuthenticationGuard guard =
                new AuthenticationGuard(tokenVerifier, authUserLookup, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(InvalidCredentialsException.class, () -> guard.check(request));
    }
}
