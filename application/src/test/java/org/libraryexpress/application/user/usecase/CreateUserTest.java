package org.libraryexpress.application.user.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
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
import org.libraryexpress.application.support.PassthroughTransactionManager;
import org.libraryexpress.application.user.dto.request.CreateUserDTO;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.core.repository.TransactionManager;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.domain.user.repository.UserRepository;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("CreateUser")
class CreateUserTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private TokenIssuer tokenIssuer;

    private final TransactionManager transactionManager = new PassthroughTransactionManager();

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should persist a pending user and activation session when actor may create the role")
    void shouldCreateUser_whenActorHasCreationPermission() {
        UUID actorId = UUID.randomUUID();
        AuthContext.set(new AuthUser(actorId, "Owner", "owner@example.com", Role.SA, UUID.randomUUID()));
        when(tokenIssuer.issueActivation(any(Session.class)))
                .thenReturn(new IssuedToken("activation-token", NOW.plusSeconds(12 * 60 * 60)));
        CreateUser useCase = new CreateUser(
                userRepository,
                sessionRepository,
                tokenIssuer,
                transactionManager,
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofHours(12));

        var result = useCase.execute(new CreateUserDTO("Admin", "admin@example.com", Role.ADMIN));

        assertEquals("activation-token", result.activationToken());
        ArgumentCaptor<Session> sessionCaptor = ArgumentCaptor.forClass(Session.class);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).create(userCaptor.capture());
        verify(sessionRepository).create(sessionCaptor.capture());
        assertEquals(result.expiresAt(), sessionCaptor.getValue().getExpiresAt());
        assertEquals(actorId, userCaptor.getValue().getCreatedBy().orElseThrow());
    }

    @Test
    @DisplayName("Should reject user creation when the actor cannot create the requested role")
    void shouldThrowPermissionDenied_whenActorCannotCreateRole() {
        AuthContext.set(new AuthUser(UUID.randomUUID(), "Admin", "admin@example.com", Role.ADMIN, UUID.randomUUID()));
        CreateUser useCase = new CreateUser(
                userRepository,
                sessionRepository,
                tokenIssuer,
                transactionManager,
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofHours(12));

        assertThrows(
                PermissionDeniedException.class,
                () -> useCase.execute(new CreateUserDTO("Root", "root@example.com", Role.SA)));

        verifyNoInteractions(userRepository, sessionRepository, tokenIssuer);
    }
}
