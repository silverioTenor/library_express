package org.libraryexpress.domain.identity.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.UnitTest;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;
import org.libraryexpress.domain.core.valueobject.Email;
import org.libraryexpress.domain.identity.enums.IdentityStatus;
import org.libraryexpress.domain.identity.security.PasswordHasher;
import org.libraryexpress.domain.identity.valueobject.PasswordHash;

@UnitTest
@DisplayName("Identity entity")
class IdentityUnitTest {

    private static final String VALID_HASH = "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";

    @Test
    @DisplayName("Should create a pending identity without a password hash")
    void shouldCreatePendingIdentity_whenEmailIsValid() {
        Identity identity = Identity.createPending("pending@example.com");

        assertNotNull(identity.getId());
        assertEquals(Email.of("pending@example.com"), identity.getEmail());
        assertEquals(IdentityStatus.PENDING_ACTIVATION, identity.getStatus());
        assertTrue(identity.getPasswordHash().isEmpty());
        assertEquals(0, identity.getFailedAttempts());
        assertTrue(identity.getLockedUntil().isEmpty());
    }

    @Test
    @DisplayName("Should create an active identity with its password hash")
    void shouldCreateActiveIdentity_whenEmailAndPasswordHashAreValid() {
        PasswordHash passwordHash = PasswordHash.of(VALID_HASH);

        Identity identity = Identity.createActive("active@example.com", passwordHash);

        assertEquals(IdentityStatus.ACTIVE, identity.getStatus());
        assertEquals(VALID_HASH, identity.getPasswordHash().orElseThrow().value());
    }

    @Test
    @DisplayName("Should normalize and hash a plain password when creating a password hash")
    void shouldCreatePasswordHash_whenPlainPasswordIsNormalized() {
        PasswordHasher passwordHasher = mock(PasswordHasher.class);
        PasswordHash passwordHash = PasswordHash.of(VALID_HASH);
        when(passwordHasher.hash(argThat(password -> password.value().equals("X".repeat(12)))))
                .thenReturn(passwordHash);

        PasswordHash result = Identity.createPasswordHash(passwordHasher, "Ｘ".repeat(12));

        assertEquals(VALID_HASH, result.value());
    }

    @Test
    @DisplayName("Should restore an identity with its persisted security state")
    void shouldRestoreIdentity_whenPersistedValuesAreValid() {
        UUID id = UUID.randomUUID();
        Instant lockedUntil = Instant.parse("2026-11-24T12:00:00Z");

        Identity identity =
                Identity.restore(id, "locked@example.com", VALID_HASH, IdentityStatus.BLOCKED, 3, lockedUntil);

        assertEquals(id, identity.getId());
        assertEquals(IdentityStatus.BLOCKED, identity.getStatus());
        assertEquals(VALID_HASH, identity.getPasswordHash().orElseThrow().value());
        assertEquals(3, identity.getFailedAttempts());
        assertEquals(lockedUntil, identity.getLockedUntil().orElseThrow());
    }

    @Test
    @DisplayName("Should restore a pending identity without a password hash")
    void shouldRestorePendingIdentity_whenPersistedHashIsNull() {
        Identity identity = Identity.restore(
                UUID.randomUUID(), "pending@example.com", null, IdentityStatus.PENDING_ACTIVATION, 0, null);

        assertTrue(identity.getPasswordHash().isEmpty());
    }

    @Test
    @DisplayName("Should reject a negative failed-attempt count")
    void shouldThrowException_whenFailedAttemptsAreNegative() {
        InvalidArgumentException exception = assertThrows(
                InvalidArgumentException.class,
                () -> Identity.restore(
                        UUID.randomUUID(), "user@example.com", VALID_HASH, IdentityStatus.ACTIVE, -1, null));

        assertTrue(exception.getMessage().contains("Failed attempts cannot be negative"));
    }

    @Test
    @DisplayName("Should reject a pending identity that has a password hash")
    void shouldThrowException_whenPendingIdentityHasPasswordHash() {
        InvalidArgumentException exception = assertThrows(
                InvalidArgumentException.class,
                () -> Identity.restore(
                        UUID.randomUUID(),
                        "pending@example.com",
                        VALID_HASH,
                        IdentityStatus.PENDING_ACTIVATION,
                        0,
                        null));

        assertTrue(exception.getMessage().contains("A pending identity cannot have a password hash"));
    }

    @Test
    @DisplayName("Should reject an active identity without a password hash")
    void shouldThrowException_whenActiveIdentityHasNoPasswordHash() {
        InvalidArgumentException exception = assertThrows(
                InvalidArgumentException.class,
                () -> Identity.restore(UUID.randomUUID(), "active@example.com", null, IdentityStatus.ACTIVE, 0, null));

        assertTrue(exception.getMessage().contains("An identity that is not pending must have a password hash"));
    }

    @Test
    @DisplayName("Should compare identities by identifier")
    void shouldBeEqual_whenIdentityIdsAreEqual() {
        UUID id = UUID.randomUUID();
        Identity firstIdentity = Identity.restore(id, "first@example.com", VALID_HASH, IdentityStatus.ACTIVE, 0, null);
        Identity secondIdentity =
                Identity.restore(id, "second@example.com", VALID_HASH, IdentityStatus.ACTIVE, 0, null);

        assertEquals(firstIdentity, secondIdentity);
        assertEquals(firstIdentity.hashCode(), secondIdentity.hashCode());
    }

    @Test
    @DisplayName("Should not compare identities as equal when identifiers differ")
    void shouldNotBeEqual_whenIdentityIdsDiffer() {
        Identity firstIdentity =
                Identity.restore(UUID.randomUUID(), "first@example.com", VALID_HASH, IdentityStatus.ACTIVE, 0, null);
        Identity secondIdentity =
                Identity.restore(UUID.randomUUID(), "second@example.com", VALID_HASH, IdentityStatus.ACTIVE, 0, null);

        assertNotEquals(firstIdentity, secondIdentity);
        assertFalse(firstIdentity.equals(null));
    }

    @Test
    @DisplayName("Should authenticate only an active identity with a password hash")
    void shouldAuthenticate_whenActiveWithHash() {
        Identity active = Identity.createActive("active@example.com", PasswordHash.of(VALID_HASH));
        Identity pending = Identity.createPending("pending@example.com");
        Identity blocked =
                Identity.restore(UUID.randomUUID(), "blocked@example.com", VALID_HASH, IdentityStatus.BLOCKED, 5, null);

        assertTrue(active.canAuthenticate());
        assertFalse(pending.canAuthenticate());
        assertFalse(blocked.canAuthenticate());
    }

    @Test
    @DisplayName("Should count the first three consecutive failures without locking")
    void shouldRemainActive_whenFirstThreeFailuresOccur() {
        Identity identity = Identity.createActive("active@example.com", PasswordHash.of(VALID_HASH));
        Instant now = Instant.parse("2026-11-24T12:00:00Z");

        Identity.FailedLoginTransition first = identity.failedLoginAt(now);
        Identity.FailedLoginTransition second = Identity.restore(
                        identity.getId(),
                        "active@example.com",
                        VALID_HASH,
                        first.status(),
                        first.failedAttempts(),
                        first.lockedUntil())
                .failedLoginAt(now);
        Identity.FailedLoginTransition third = Identity.restore(
                        identity.getId(),
                        "active@example.com",
                        VALID_HASH,
                        second.status(),
                        second.failedAttempts(),
                        second.lockedUntil())
                .failedLoginAt(now);

        assertEquals(1, first.failedAttempts());
        assertEquals(2, second.failedAttempts());
        assertEquals(3, third.failedAttempts());
        assertEquals(IdentityStatus.ACTIVE, third.status());
        assertNull(third.lockedUntil());
    }

    @Test
    @DisplayName("Should lock the account for thirty minutes on the fourth consecutive failure")
    void shouldLock_whenFourthConsecutiveFailureOccurs() {
        Instant now = Instant.parse("2026-11-24T12:00:00Z");
        Identity identity =
                Identity.restore(UUID.randomUUID(), "active@example.com", VALID_HASH, IdentityStatus.ACTIVE, 3, null);

        Identity.FailedLoginTransition transition = identity.failedLoginAt(now);

        assertEquals(IdentityStatus.ACTIVE, transition.status());
        assertEquals(4, transition.failedAttempts());
        assertEquals(now.plusSeconds(1800), transition.lockedUntil());
    }

    @Test
    @DisplayName("Should block the account on the first failure after its lock expires")
    void shouldBlock_whenFailureOccursAfterLockExpires() {
        Instant now = Instant.parse("2026-11-24T12:31:00Z");
        Identity identity = Identity.restore(
                UUID.randomUUID(), "active@example.com", VALID_HASH, IdentityStatus.ACTIVE, 4, now.minusSeconds(60));

        Identity.FailedLoginTransition transition = identity.failedLoginAt(now);

        assertEquals(IdentityStatus.BLOCKED, transition.status());
        assertEquals(5, transition.failedAttempts());
        assertNull(transition.lockedUntil());
    }

    @Test
    @DisplayName("Should normalize the typed password and delegate the verification")
    void shouldVerifyPassword_whenPasswordIsNormalized() {
        PasswordHasher passwordHasher = mock(PasswordHasher.class);
        PasswordHash passwordHash = PasswordHash.of(VALID_HASH);
        when(passwordHasher.verify(argThat(password -> password.value().equals("X".repeat(12))), eq(passwordHash)))
                .thenReturn(true);

        assertTrue(Identity.verifyPassword(passwordHasher, passwordHash, "Ｘ".repeat(12)));
    }

    @Test
    @DisplayName("Should answer false when the hasher does not match the password")
    void shouldReturnFalse_whenPasswordDoesNotMatch() {
        PasswordHasher passwordHasher = mock(PasswordHasher.class);
        PasswordHash passwordHash = PasswordHash.of(VALID_HASH);
        when(passwordHasher.verify(any(), eq(passwordHash))).thenReturn(false);

        assertFalse(Identity.verifyPassword(passwordHasher, passwordHash, "N0tCommon-LongPassword!2026"));
    }

    @Test
    @DisplayName("Should reject a password outside the policy without touching the hasher")
    void shouldThrow_whenPasswordViolatesPolicy() {
        PasswordHasher passwordHasher = mock(PasswordHasher.class);

        assertThrows(
                InvalidArgumentException.class,
                () -> Identity.verifyPassword(passwordHasher, PasswordHash.of(VALID_HASH), "short"));
        verifyNoInteractions(passwordHasher);
    }
}
