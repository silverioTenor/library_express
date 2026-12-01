package org.libraryexpress.infrastructure.repository.jdbc;

import static org.libraryexpress.infrastructure.repository.error.SqlErrors.ACTIVE_SESSION_CONSTRAINT;
import static org.libraryexpress.infrastructure.repository.error.SqlErrors.PG_UNIQUE_VIOLATION;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.libraryexpress.domain.auth.DuplicateSessionViolationException;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.enums.SessionType;
import org.libraryexpress.domain.auth.repository.SessionRepository;

public class SessionDbRepository implements SessionRepository {
    private static final String INSERT_SESSION = """
            INSERT INTO auth_session (id, identity_id, type_id, created_at, expires_at, revoked_at)
            VALUES (?, ?, (SELECT id FROM session_type WHERE name = ?), ?, ?, ? )
            """;

    private static final String REVOKE_SESSION = """
            UPDATE auth_session SET revoked_at = ?
            WHERE identity_id = ? AND type_id = (SELECT id FROM session_type WHERE upper(name) = 'AUTH') AND revoked_at IS NULL
            """;

    private static final String DELETE_EXPIRED_SESSIONS =
            "DELETE FROM auth_session WHERE expires_at <= CURRENT_TIMESTAMP";

    private static final String CONSUME_ACTIVATION = """
            UPDATE auth_session
               SET revoked_at = ?
             WHERE id = ?
               AND type_id = (SELECT id FROM session_type WHERE name = 'ACTIVATION')
               AND revoked_at IS NULL
               AND expires_at > ?
            RETURNING identity_id
            """;

    private static final String REVOKE_ACTIVATION = """
            UPDATE auth_session
               SET revoked_at = ?
             WHERE identity_id = ?
               AND type_id = (SELECT id FROM session_type WHERE name = 'ACTIVATION')
               AND revoked_at IS NULL
            """;

    private static final String SELECT_ACTIVE_AUTH_SESSION = """
            SELECT s.id, s.identity_id, s.created_at, s.expires_at, s.revoked_at
              FROM auth_session s
             WHERE s.id = ?
               AND s.type_id = (SELECT id FROM session_type WHERE name = 'AUTH')
               AND s.revoked_at IS NULL
               AND s.expires_at > ?
            """;

    private static final String REVOKE_BY_ID = """
            UPDATE auth_session
               SET revoked_at = ?
             WHERE id = ?
               AND type_id = (SELECT id FROM session_type WHERE name = 'AUTH')
               AND revoked_at IS NULL
            """;

    private final DataSource dataSource;

    public SessionDbRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void create(Session session) {
        try (Connection connection = dataSource.getConnection()) {
            deleteExpiredSessions(connection);
            insertSession(connection, session);
        } catch (SQLException e) {
            if (PG_UNIQUE_VIOLATION.equals(e.getSQLState())
                    && e.getMessage() != null
                    && e.getMessage().contains(ACTIVE_SESSION_CONSTRAINT)) {
                throw new DuplicateSessionViolationException();
            }
            throw new RuntimeException("SQL error: create session failed. " + e.getMessage(), e.getCause());
        }
    }

    private void deleteExpiredSessions(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DELETE_EXPIRED_SESSIONS)) {
            statement.executeUpdate();
        }
    }

    private void insertSession(Connection connection, Session session) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_SESSION)) {
            int parameterIndex = 1;

            statement.setObject(parameterIndex++, session.getId());
            statement.setObject(parameterIndex++, session.getIdentityId());
            statement.setString(parameterIndex++, session.getType().name());
            statement.setObject(parameterIndex++, session.getCreatedAt().atOffset(ZoneOffset.UTC));
            statement.setObject(parameterIndex++, session.getExpiresAt().atOffset(ZoneOffset.UTC));
            statement.setNull(parameterIndex, Types.TIMESTAMP_WITH_TIMEZONE);
            statement.execute();
        }
    }

    @Override
    public void revoke(UUID identityId, Instant revokedAt) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(REVOKE_SESSION)) {
            int parameterIndex = 1;

            statement.setObject(parameterIndex++, revokedAt.atOffset(ZoneOffset.UTC));
            statement.setObject(parameterIndex, identityId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("SQL error: revoke session failed. " + e.getMessage(), e.getCause());
        }
    }

    @Override
    public Optional<UUID> consumeActivation(UUID sessionId, Instant now) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(CONSUME_ACTIVATION)) {
            statement.setObject(1, now.atOffset(ZoneOffset.UTC));
            statement.setObject(2, sessionId);
            statement.setObject(3, now.atOffset(ZoneOffset.UTC));

            try (var resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(resultSet.getObject("identity_id", UUID.class));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("SQL error: consume activation session failed.", e);
        }

        return Optional.empty();
    }

    @Override
    public void revokeActivation(UUID identityId, Instant revokedAt) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(REVOKE_ACTIVATION)) {
            statement.setObject(1, revokedAt.atOffset(ZoneOffset.UTC));
            statement.setObject(2, identityId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("SQL error: revoke activation session failed.", e);
        }
    }

    @Override
    public Optional<Session> getActiveAuthSession(UUID sessionId, Instant now) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(SELECT_ACTIVE_AUTH_SESSION)) {
            statement.setObject(1, sessionId);
            statement.setObject(2, now.atOffset(ZoneOffset.UTC));

            try (var resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(Session.restore(
                            resultSet.getObject("id", UUID.class),
                            resultSet.getObject("identity_id", UUID.class),
                            SessionType.AUTH,
                            resultSet
                                    .getObject("created_at", java.time.OffsetDateTime.class)
                                    .toInstant(),
                            resultSet
                                    .getObject("expires_at", java.time.OffsetDateTime.class)
                                    .toInstant(),
                            resultSet.getObject("revoked_at", java.time.OffsetDateTime.class) == null
                                    ? null
                                    : resultSet
                                            .getObject("revoked_at", java.time.OffsetDateTime.class)
                                            .toInstant()));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("SQL error: find active authentication session failed.", e);
        }

        return Optional.empty();
    }

    @Override
    public boolean revokeById(UUID sessionId, Instant revokedAt) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(REVOKE_BY_ID)) {
            statement.setObject(1, revokedAt.atOffset(ZoneOffset.UTC));
            statement.setObject(2, sessionId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new RuntimeException("SQL error: revoke authentication session failed.", e);
        }
    }
}
