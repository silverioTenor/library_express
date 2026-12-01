package org.libraryexpress.application.user.usecase;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.libraryexpress.application.UnitTest;
import org.libraryexpress.application.auth.AuthContext;
import org.libraryexpress.application.auth.AuthUser;
import org.libraryexpress.domain.core.exception.PermissionDeniedException;
import org.libraryexpress.domain.identity.entity.Identity;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.identity.exception.IdentityNotBlockedException;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;
import org.libraryexpress.domain.user.entity.User;
import org.libraryexpress.domain.user.enums.Role;
import org.libraryexpress.domain.user.exception.UserNotFoundException;
import org.libraryexpress.domain.user.repository.UserRepository;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@UnitTest
@ExtendWith(MockitoExtension.class)
@DisplayName("UnlockUser")
class UnlockUserTest {

    private static final String HASH = "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";

    @Mock
    private UserRepository userRepository;

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    @Test
    @DisplayName("Should unlock a blocked subordinate when the actor has hierarchical authority")
    void shouldUnlockUser_whenTargetIsBlockedAndActorIsAuthorized() {
        UUID targetId = UUID.randomUUID();
        Identity blocked =
                Identity.restore(UUID.randomUUID(), "operator@example.com", HASH, IdentityStatus.BLOCKED, 5, null);
        User target = User.create("Operator", Role.OPERATOR, blocked, UUID.randomUUID());
        AuthContext.set(
                new AuthUser(UUID.randomUUID(), "Administrator", "admin@example.com", Role.ADMIN, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.unlock(blocked.getId())).thenReturn(true);

        new UnlockUser(userRepository).execute(targetId);

        verify(userRepository).unlock(blocked.getId());
    }

    @Test
    @DisplayName("Should reject unlocking a user outside the actor's hierarchy")
    void shouldThrowPermissionDenied_whenTargetRoleIsNotCreatableByActor() {
        UUID targetId = UUID.randomUUID();
        User target = User.create(
                "Administrator",
                Role.ADMIN,
                Identity.createActive("admin@example.com", PasswordHash.of(HASH)),
                UUID.randomUUID());
        AuthContext.set(new AuthUser(
                UUID.randomUUID(), "Supervisor", "supervisor@example.com", Role.SUPERVISOR, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));

        assertThrows(PermissionDeniedException.class, () -> new UnlockUser(userRepository).execute(targetId));

        verify(userRepository, never()).unlock(target.getIdentity().getId());
    }

    @Test
    @DisplayName("Should reject unlocking a user who is not blocked")
    void shouldThrowBusinessViolation_whenTargetIsNotBlocked() {
        UUID targetId = UUID.randomUUID();
        User target = User.create(
                "Operator",
                Role.OPERATOR,
                Identity.createActive("operator@example.com", PasswordHash.of(HASH)),
                UUID.randomUUID());
        AuthContext.set(
                new AuthUser(UUID.randomUUID(), "Administrator", "admin@example.com", Role.ADMIN, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.of(target));

        assertThrows(IdentityNotBlockedException.class, () -> new UnlockUser(userRepository).execute(targetId));
    }

    @Test
    @DisplayName("Should return not found when the target user does not exist")
    void shouldThrowNotFound_whenTargetDoesNotExist() {
        UUID targetId = UUID.randomUUID();
        AuthContext.set(
                new AuthUser(UUID.randomUUID(), "Administrator", "admin@example.com", Role.ADMIN, UUID.randomUUID()));
        when(userRepository.getById(targetId)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> new UnlockUser(userRepository).execute(targetId));
    }
}
