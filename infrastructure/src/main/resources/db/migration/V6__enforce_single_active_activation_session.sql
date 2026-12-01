-- At most one non-revoked ACTIVATION session per identity (type_id 2 = ACTIVATION).
-- Expiry cannot be part of the predicate, so issuing a new activation token
-- revokes the previous row in the same transaction.
CREATE UNIQUE INDEX uq_auth_session_one_active_activation_per_identity
     ON auth_session (identity_id)
     WHERE type_id = 2 AND revoked_at IS NULL;