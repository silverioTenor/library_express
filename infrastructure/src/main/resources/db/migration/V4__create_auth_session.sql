-- Closed lookup; ids are explicit and mirrored by the domain SessionType.
CREATE TABLE session_type (
     id SMALLINT PRIMARY KEY,
     name VARCHAR(30) NOT NULL UNIQUE
);

INSERT INTO session_type (id, name) VALUES
     (1, 'AUTH'),
     (2, 'ACTIVATION');

-- One table for login sessions and activation tokens. The id is the `sid` claim.
-- No secrets are stored: expiry comes from expires_at, revocation from revoked_at.
CREATE TABLE auth_session (
     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     identity_id UUID NOT NULL REFERENCES identity(id),
     type_id SMALLINT NOT NULL REFERENCES session_type(id),
     created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
     expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
     revoked_at TIMESTAMP WITH TIME ZONE NULL,
     CONSTRAINT ck_auth_session_expires_after_created CHECK (expires_at > created_at)
);

CREATE INDEX idx_auth_session_identity_id ON auth_session (identity_id);
CREATE INDEX idx_auth_session_expires_at ON auth_session (expires_at);