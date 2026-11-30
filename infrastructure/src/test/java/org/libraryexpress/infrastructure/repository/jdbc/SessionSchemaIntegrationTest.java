package org.libraryexpress.infrastructure.repository.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
