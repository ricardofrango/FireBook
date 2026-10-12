-- Users, sessions, and failed login attempts (FOUND-003).

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         TEXT        NOT NULL,
    name          TEXT        NOT NULL,
    password_hash TEXT        NOT NULL,
    role          TEXT        NOT NULL CHECK (role IN ('administrator', 'coordinator_technician', 'maintenance_technician', 'administrative')),
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL
);

-- Emails are unique regardless of case
CREATE UNIQUE INDEX users_email_key ON users (lower(email));

-- Sessions are kept after they end, for traceability (REQUIREMENTS section 23.4)
CREATE TABLE sessions (
    id                 UUID PRIMARY KEY,
    user_id            UUID        NOT NULL REFERENCES users (id),
    refresh_token_hash TEXT        NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL,
    last_refreshed_at  TIMESTAMPTZ NOT NULL,
    expires_at         TIMESTAMPTZ NOT NULL,
    revoked_at         TIMESTAMPTZ
);

CREATE INDEX sessions_user_id_idx ON sessions (user_id);

CREATE TABLE failed_logins (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email        TEXT        NOT NULL,
    attempted_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX failed_logins_email_attempted_at_idx ON failed_logins (email, attempted_at);
