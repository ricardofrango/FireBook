-- A user can hold several profiles (for example technician in charge and maintenance technician).
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users (id),
    role    TEXT NOT NULL CHECK (role IN ('administrator', 'coordinator_technician', 'technician_in_charge', 'maintenance_technician', 'administrative')),
    PRIMARY KEY (user_id, role)
);

INSERT INTO user_roles (user_id, role) SELECT id, role FROM users;

-- Dropping the column also drops its CHECK constraint
ALTER TABLE users DROP COLUMN role;
