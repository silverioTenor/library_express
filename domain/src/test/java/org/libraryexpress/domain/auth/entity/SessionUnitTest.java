package org.libraryexpress.domain.auth.entity;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.UnitTest;
import org.libraryexpress.domain.auth.enums.SessionType;
import org.libraryexpress.domain.core.exception.InvalidArgumentException;

@UnitTest
@DisplayName("Session entity")
class SessionUnitTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-28T12:00:00Z");
    private static final UUID IDENTITY_ID = UUID.randomUUID();

    @Test
    @DisplayName("Should create an authentication session that expires exactly twelve hours later")
    void shouldCreateAuthSession_whenIdentityAndClockAreValid() {
        Clock clock = Clock.fixed(CREATED_AT, ZoneOffset.UTC);

        Session session = Session.create(IDENTITY_ID, clock);

        assertEquals(SessionType.AUTH, session.getType());
        assertEquals(CREATED_AT, session.getCreatedAt());
        assertEquals(CREATED_AT.plusSeconds(12 * 60 * 60), session.getExpiresAt());
        assertNull(session.getRevokedAt());
    }

    @Test
    @DisplayName("Should create an activation session that expires exactly twelve hours later")
    void shouldCreateActivationSession_whenIdentityAndClockAreValid() {
        Clock clock = Clock.fixed(CREATED_AT, ZoneOffset.UTC);

        Session session = Session.createActivation(IDENTITY_ID, clock);

        assertEquals(SessionType.ACTIVATION, session.getType());
        assertEquals(CREATED_AT.plusSeconds(12 * 60 * 60), session.getExpiresAt());
    }

    @Test
    @DisplayName("Should reject a session when any required value is null")
    void shouldThrowException_whenRequiredValuesAreNull() {
        UUID id = UUID.randomUUID();
        Instant expiresAt = CREATED_AT.plusSeconds(60);

        assertAll(
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(null, IDENTITY_ID, SessionType.AUTH, CREATED_AT, expiresAt, null)),
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(id, null, SessionType.AUTH, CREATED_AT, expiresAt, null)),
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(id, IDENTITY_ID, null, CREATED_AT, expiresAt, null)),
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(id, IDENTITY_ID, SessionType.AUTH, null, expiresAt, null)),
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(id, IDENTITY_ID, SessionType.AUTH, CREATED_AT, null, null)));
    }

    @Test
    @DisplayName("Should reject an expiration that is not after the creation time")
    void shouldThrowException_whenExpirationIsNotAfterCreation() {
        UUID id = UUID.randomUUID();

        assertAll(
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(id, IDENTITY_ID, SessionType.AUTH, CREATED_AT, CREATED_AT, null)),
                () -> assertThrows(
                        InvalidArgumentException.class,
                        () -> Session.restore(
                                id, IDENTITY_ID, SessionType.AUTH, CREATED_AT, CREATED_AT.minusNanos(1), null)));
    }

    @Test
    @DisplayName("Should report an unrevoked session as active before it expires")
    void shouldBeActive_whenCurrentTimeIsBeforeExpiration() {
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Session session = createSession(expiresAt, null);
        Clock clock = Clock.fixed(expiresAt.minusNanos(1), ZoneOffset.UTC);

        assertTrue(session.isActive(clock));
    }

    @Test
    @DisplayName("Should report a session as inactive at its expiration time")
    void shouldBeInactive_whenCurrentTimeEqualsExpiration() {
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Session session = createSession(expiresAt, null);
        Clock clock = Clock.fixed(expiresAt, ZoneOffset.UTC);

        assertFalse(session.isActive(clock));
    }

    @Test
    @DisplayName("Should report a revoked session as inactive before expiration")
    void shouldBeInactive_whenSessionIsRevoked() {
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Session session = createSession(expiresAt, CREATED_AT.plusSeconds(30));
        Clock clock = Clock.fixed(CREATED_AT.plusSeconds(31), ZoneOffset.UTC);

        assertFalse(session.isActive(clock));
    }

    @Test
    @DisplayName("Should preserve all persisted values when restoring a session")
    void shouldRestoreSession_whenPersistedValuesAreValid() {
        UUID id = UUID.randomUUID();
        UUID identityId = UUID.randomUUID();
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Instant revokedAt = CREATED_AT.plusSeconds(30);

        Session session = Session.restore(id, identityId, SessionType.ACTIVATION, CREATED_AT, expiresAt, revokedAt);

        assertEquals(id, session.getId());
        assertEquals(identityId, session.getIdentityId());
        assertEquals(SessionType.ACTIVATION, session.getType());
        assertEquals(CREATED_AT, session.getCreatedAt());
        assertEquals(expiresAt, session.getExpiresAt());
        assertEquals(revokedAt, session.getRevokedAt());
    }

    @Test
    @DisplayName("Should compare sessions using only their identifiers")
    void shouldBeEqual_whenSessionIdsAreEqual() {
        UUID id = UUID.randomUUID();
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Session firstSession = Session.restore(id, IDENTITY_ID, SessionType.AUTH, CREATED_AT, expiresAt, null);
        Session secondSession = Session.restore(
                id,
                UUID.randomUUID(),
                SessionType.ACTIVATION,
                CREATED_AT.plusSeconds(1),
                expiresAt.plusSeconds(1),
                CREATED_AT.plusSeconds(2));

        assertEquals(firstSession, secondSession);
        assertEquals(firstSession.hashCode(), secondSession.hashCode());
    }

    @Test
    @DisplayName("Should not compare sessions as equal when identifiers differ")
    void shouldNotBeEqual_whenSessionIdsDiffer() {
        Instant expiresAt = CREATED_AT.plusSeconds(60);
        Session firstSession = createSession(expiresAt, null);
        Session secondSession =
                Session.restore(UUID.randomUUID(), IDENTITY_ID, SessionType.AUTH, CREATED_AT, expiresAt, null);

        assertNotEquals(firstSession, secondSession);
        assertNotEquals(firstSession, null);
    }

    private Session createSession(Instant expiresAt, Instant revokedAt) {
        return Session.restore(UUID.randomUUID(), IDENTITY_ID, SessionType.AUTH, CREATED_AT, expiresAt, revokedAt);
    }
}
