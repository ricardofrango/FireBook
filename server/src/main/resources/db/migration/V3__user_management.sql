-- User management (MVP-001). Users given a temporary password by an administrator must choose
-- their own before using the application.
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
