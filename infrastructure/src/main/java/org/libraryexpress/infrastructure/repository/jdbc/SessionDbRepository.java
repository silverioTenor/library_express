package org.libraryexpress.infrastructure.repository.jdbc;

import static org.libraryexpress.infrastructure.repository.error.SqlErrors.ACTIVE_SESSION_CONSTRAINT;
import static org.libraryexpress.infrastructure.repository.error.SqlErrors.PG_UNIQUE_VIOLATION;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import javax.sql.DataSource;
import org.libraryexpress.domain.auth.DuplicateSessionViolationException;
import org.libraryexpress.domain.auth.entity.Session;
import org.libraryexpress.domain.auth.repository.SessionRepository;

public class SessionDbRepository implements SessionRepository {
    private static final String INSERT_SESSION = """
            INSERT INTO auth_session (id, identity_id, type_id, created_at, expires_at, revoked_at)
            VALUES (?, ?, (SELECT id FROM session_type WHERE name = ?), ?, ?, ? )
            """;

    private static final String REVOKE_SESSION = """
            UPDATE auth_session SET revoked_at = ?
            WHERE identity_id = ? AND type_id = (SELECT id FROM session_type WHERE upper(name) = 'AUTH') AND revoked_at = NULL
            """;

    private final DataSource dataSource;

    public SessionDbRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void create(Session session) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(INSERT_SESSION)) {
            int parameterIndex = 1;

            statement.setObject(parameterIndex++, session.getId());
            statement.setObject(parameterIndex++, session.getIdentityId());
            statement.setString(parameterIndex++, session.getType().name());
            statement.setObject(parameterIndex++, session.getCreatedAt().atOffset(ZoneOffset.UTC));
            statement.setObject(parameterIndex++, session.getExpiresAt().atOffset(ZoneOffset.UTC));
            statement.setNull(parameterIndex, Types.TIMESTAMP_WITH_TIMEZONE);
            statement.execute();
        } catch (SQLException e) {
            if (PG_UNIQUE_VIOLATION.equals(e.getSQLState())
                    && e.getMessage() != null
                    && e.getMessage().contains(ACTIVE_SESSION_CONSTRAINT)) {
                throw new DuplicateSessionViolationException();
            }
            throw new RuntimeException("SQL error: create session failed. " + e.getMessage(), e.getCause());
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
}
