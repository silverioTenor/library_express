package org.libraryexpress.application.user.usecase;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.application.support.PassthroughTransactionManager;
import org.libraryexpress.domain.auth.BlockedIdentityException;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;
import org.libraryexpress.domain.auth.security.IssuedToken;
import org.libraryexpress.domain.auth.security.TokenIssuer;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.domain.user.repository.UserRepository;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("ReissueActivationToken")
class ReissueActivationTokenTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final String HASH = "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";

    @Mock
    private UserRepository userRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private TokenIssuer tokenIssuer;

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should revoke the prior activation session before creating its replacement")
    void shouldReplaceActivationSession_whenActorMayReissueForTargetRole() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = User.create("Administrator", Role.ADMIN, Identity.createPending("admin@example.com"), actorId);
        AuthContext.set(new AuthUser(actorId, "Owner", "owner@example.com", Role.SA, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));
        when(tokenIssuer.issueActivation(any(Session.class)))
                .thenReturn(new IssuedToken("replacement-token", NOW.plusSeconds(12 * 60 * 60)));
        ReissueActivationToken useCase = new ReissueActivationToken(
                userRepository,
                sessionRepository,
                tokenIssuer,
                new PassthroughTransactionManager(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofHours(12));

        useCase.execute(targetId);

        InOrder order = inOrder(sessionRepository);
        order.verify(sessionRepository).revokeActivation(target.getIdentity().getId(), NOW);
        order.verify(sessionRepository).create(any(Session.class));
    }

    @Test
    @DisplayName("Should reject a blocked account before issuing another activation token")
    void shouldRejectReissue_whenTargetIsBlocked() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        Identity blocked =
                Identity.restore(UUID.randomUUID(), "admin@example.com", HASH, IdentityStatus.BLOCKED, 5, null);
        User target = User.create("Administrator", Role.ADMIN, blocked, actorId);
        AuthContext.set(new AuthUser(actorId, "Owner", "owner@example.com", Role.SA, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));
        ReissueActivationToken useCase = new ReissueActivationToken(
                userRepository,
                sessionRepository,
                tokenIssuer,
                new PassthroughTransactionManager(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofHours(12));

        assertThrows(BlockedIdentityException.class, () -> useCase.execute(targetId));

        verify(sessionRepository, Mockito.never()).revokeActivation(any(), any());
        verify(tokenIssuer, Mockito.never()).issueActivation(any());
    }

    @Test
    @DisplayName("Should enforce the creation hierarchy when reissuing for a target")
    void shouldRejectReissue_whenActorCannotCreateTargetRole() {
        UUID targetId = UUID.randomUUID();
        UUID creatorId = UUID.randomUUID();
        User target = User.create("Administrator", Role.ADMIN, Identity.createPending("admin@example.com"), creatorId);
        AuthContext.set(new AuthUser(
                UUID.randomUUID(), "Supervisor", "supervisor@example.com", Role.SUPERVISOR, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));
        ReissueActivationToken useCase = new ReissueActivationToken(
                userRepository,
                sessionRepository,
                tokenIssuer,
                new PassthroughTransactionManager(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofHours(12));

        assertThrows(PermissionDeniedException.class, () -> useCase.execute(targetId));

        verify(sessionRepository, Mockito.never()).create(any());
    }
}
