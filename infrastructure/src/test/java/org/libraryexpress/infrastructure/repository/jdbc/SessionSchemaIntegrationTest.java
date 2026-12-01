package org.libraryexpress.infrastructure.repository.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.enums.SessionType;
import org.libraryexpress.infrastructure.IntegrationTest;
import org.libraryexpress.infrastructure.config.database.PostgresTestContainerConfig;

@IntegrationTest
@DisplayName("Session schema integration tests")
class SessionSchemaIntegrationTest extends PostgresTestContainerConfig {

    private static final Instant CREATED_AT = Instant.parse("2026-11-28T12:00:00Z");

    @Test
    @DisplayName("Should keep session type enum names in parity with the seeded table")
    void shouldMatchSessionTypeNames_whenSchemaIsMigratedFromZero() throws SQLException {
        Set<String> enumNames =
                Arrays.stream(SessionType.values()).map(Enum::name).collect(Collectors.toSet());
        Set<String> tableNames = new HashSet<>(readSessionTypeRows().values());

        assertEquals(enumNames, tableNames);
    }

    @Test
    @DisplayName("Should reject a session with an unknown session type")
    void shouldRejectUnknownSessionType_whenSessionIsInsertedDirectly() throws SQLException {
        UUID identityId = insertIdentity();

        assertThrows(
                SQLException.class,
                () -> insertSession(UUID.randomUUID(), identityId, 99, CREATED_AT, CREATED_AT.plusSeconds(60)));
    }

    @Test
    @DisplayName("Should reject a session with an unknown identity")
    void shouldRejectUnknownIdentity_whenSessionIsInsertedDirectly() {
        assertThrows(
                SQLException.class,
                () -> insertSession(UUID.randomUUID(), UUID.randomUUID(), 1, CREATED_AT, CREATED_AT.plusSeconds(60)));
    }

    @Test
    @DisplayName("Should reject a session whose expiration is not after its creation")
    void shouldRejectExpirationNotAfterCreation_whenSessionIsInsertedDirectly() throws SQLException {
        UUID identityId = insertIdentity();

        assertThrows(SQLException.class, () -> insertSession(UUID.randomUUID(), identityId, 1, CREATED_AT, CREATED_AT));
        assertThrows(
                SQLException.class,
                () -> insertSession(UUID.randomUUID(), identityId, 1, CREATED_AT, CREATED_AT.minusNanos(1)));
    }

    @Test
    @DisplayName("Should allow only one unrevoked activation session per identity")
    void shouldRejectSecondActiveActivationSession_whenFirstWasNotRevoked() throws SQLException {
        UUID identityId = insertIdentity();
        UUID firstSessionId = UUID.randomUUID();
        insertSession(firstSessionId, identityId, 2, CREATED_AT, CREATED_AT.plusSeconds(60));

        assertThrows(
                SQLException.class,
                () -> insertSession(UUID.randomUUID(), identityId, 2, CREATED_AT, CREATED_AT.plusSeconds(120)));

        executeSql("UPDATE auth_session SET revoked_at = ? WHERE id = ?", Timestamp.from(CREATED_AT), firstSessionId);
        insertSession(UUID.randomUUID(), identityId, 2, CREATED_AT, CREATED_AT.plusSeconds(120));
    }

    @Test
    @DisplayName("Should allow an authentication session to coexist with an activation session")
    void shouldAllowAuthAndActivationSessions_whenBothAreUnrevoked() throws SQLException {
        UUID identityId = insertIdentity();

        insertSession(UUID.randomUUID(), identityId, 1, CREATED_AT, CREATED_AT.plusSeconds(60));
        insertSession(UUID.randomUUID(), identityId, 2, CREATED_AT, CREATED_AT.plusSeconds(60));
    }

    @Test
    @DisplayName("Should atomically consume an activation session only once")
    void shouldConsumeActivationOnce_whenTokenIsUsedTwice() throws SQLException {
        UUID identityId = insertIdentity();
        Session activation = Session.createActivation(identityId, Clock.fixed(CREATED_AT, ZoneOffset.UTC));
        SessionDbRepository repository = new SessionDbRepository(dataSource);
        repository.create(activation);

        assertEquals(
                identityId,
                repository.consumeActivation(activation.getId(), CREATED_AT).orElseThrow());
        assertEquals(java.util.Optional.empty(), repository.consumeActivation(activation.getId(), CREATED_AT));
    }

    @Test
    @DisplayName("Should allow only one concurrent activation token consumer")
    void shouldConsumeActivationAtomically_whenTwoRequestsRace() throws Exception {
        UUID identityId = insertIdentity();
        Session activation = Session.createActivation(identityId, Clock.fixed(CREATED_AT, ZoneOffset.UTC));
        SessionDbRepository repository = new SessionDbRepository(dataSource);
        repository.create(activation);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<java.util.Optional<UUID>> first = executor.submit(() -> {
                start.await();
                return repository.consumeActivation(activation.getId(), CREATED_AT);
            });
            Future<java.util.Optional<UUID>> second = executor.submit(() -> {
                start.await();
                return repository.consumeActivation(activation.getId(), CREATED_AT);
            });

            start.countDown();

            int successfulConsumers =
                    (first.get().isPresent() ? 1 : 0) + (second.get().isPresent() ? 1 : 0);
            assertEquals(1, successfulConsumers);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("Should purge expired sessions on insert while preserving active sessions")
    void shouldPurgeExpiredSessions_whenCreatingANewSession() throws SQLException {
        Instant now = Instant.now();
        UUID expiredIdentityId = insertIdentity();
        UUID activeIdentityId = insertIdentity();
        UUID newIdentityId = insertIdentity();
        UUID expiredSessionId = UUID.randomUUID();
        UUID activeSessionId = UUID.randomUUID();
        insertSession(
                expiredSessionId, expiredIdentityId, 1, now.minus(Duration.ofHours(2)), now.minus(Duration.ofHours(1)));
        insertSession(
                activeSessionId, activeIdentityId, 1, now.minus(Duration.ofHours(1)), now.plus(Duration.ofHours(1)));
        SessionDbRepository repository = new SessionDbRepository(dataSource);
        Session newSession = Session.create(newIdentityId, Clock.systemUTC());

        repository.create(newSession);

        assertFalse(sessionExists(expiredSessionId));
        assertTrue(sessionExists(activeSessionId));
        assertTrue(sessionExists(newSession.getId()));
    }

    private boolean sessionExists(UUID sessionId) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM auth_session WHERE id = ?")) {
            statement.setObject(1, sessionId);

            try (var resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private Map<Integer, String> readSessionTypeRows() throws SQLException {
        Map<Integer, String> sessionTypes = new HashMap<>();
        String query = "SELECT id, name FROM session_type";

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(query);
                var resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                sessionTypes.put(resultSet.getInt("id"), resultSet.getString("name"));
            }
        }

        return sessionTypes;
    }

    private UUID insertIdentity() throws SQLException {
        UUID identityId = UUID.randomUUID();

        executeSql("""
                INSERT INTO identity (id, email, status_id)
                VALUES (?, ?, ?)
                """, identityId, identityId + "@example.com", 1);

        return identityId;
    }

    private void insertSession(UUID sessionId, UUID identityId, int typeId, Instant createdAt, Instant expiresAt)
            throws SQLException {
        executeSql("""
                INSERT INTO auth_session (id, identity_id, type_id, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?)
                """, sessionId, identityId, typeId, Timestamp.from(createdAt), Timestamp.from(expiresAt));
    }

    private void executeSql(String sql, Object... parameters) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }

            statement.executeUpdate();
        }
    }
}
