-- At most one non-revoked AUTH session per identity (type_id 1 = AUTH).
-- Expiry cannot be part of the predicate, so the login revokes every previous row first.
CREATE UNIQUE INDEX uq_auth_session_one_active_auth_per_identity
     ON auth_session (identity_id)
     WHERE type_id = 1 AND revoked_at IS NULL;