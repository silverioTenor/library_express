package org.libraryexpress.infrastructure.repository.error;

public class SqlErrors {

    public static final String PG_UNIQUE_VIOLATION = "23505";
    public static final String ACTIVE_SESSION_CONSTRAINT = "uq_auth_session_one_active_auth_per_identity";
}
