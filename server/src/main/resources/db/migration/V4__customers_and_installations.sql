-- Customers and installations (MVP-002, REQUIREMENTS sections 4.2 and 4.3).
-- Rows are never deleted: customers and installations are made inactive, so history keeps pointing to them.

CREATE TABLE customers (
    id                      UUID PRIMARY KEY,
    -- Typed by the office (to confirm with the client), unique regardless of case
    number                  TEXT        NOT NULL,
    name                    TEXT        NOT NULL,
    tax_number              TEXT,
    billing_address         TEXT,
    billing_postal_code     TEXT,
    billing_city            TEXT,
    billing_municipality    TEXT,
    billing_district        TEXT,
    contact_name            TEXT,
    contact_phone           TEXT,
    contact_email           TEXT,
    status                  TEXT        NOT NULL CHECK (status IN ('active', 'inactive', 'blocked')),
    admin_notes             TEXT,
    report_email_consent    BOOLEAN     NOT NULL DEFAULT FALSE,
    data_processing_consent BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ NOT NULL,
    created_by              UUID        NOT NULL REFERENCES users (id),
    updated_at              TIMESTAMPTZ NOT NULL,
    updated_by              UUID        NOT NULL REFERENCES users (id)
);

CREATE UNIQUE INDEX customers_number_key ON customers (lower(number));
CREATE INDEX customers_name_idx ON customers (lower(name));

-- Additional contacts of a customer, in the order the office entered them. Replaced as a whole on each edit.
CREATE TABLE customer_contacts (
    id          UUID PRIMARY KEY,
    customer_id UUID    NOT NULL REFERENCES customers (id),
    position    INTEGER NOT NULL,
    name        TEXT    NOT NULL,
    role        TEXT,
    phone       TEXT,
    email       TEXT
);

CREATE INDEX customer_contacts_customer_id_idx ON customer_contacts (customer_id);

CREATE TABLE installations (
    id                    UUID PRIMARY KEY,
    customer_id           UUID             NOT NULL REFERENCES customers (id),
    name                  TEXT             NOT NULL,
    address               TEXT,
    postal_code           TEXT,
    city                  TEXT,
    municipality          TEXT,
    district              TEXT,
    building              TEXT,
    block                 TEXT,
    floor                 TEXT,
    zone                  TEXT,
    latitude              DOUBLE PRECISION,
    longitude             DOUBLE PRECISION,
    access_instructions   TEXT,
    site_contact_name     TEXT,
    site_contact_phone    TEXT,
    periodicity           TEXT             NOT NULL CHECK (periodicity IN ('annual', 'semiannual', 'quarterly', 'monthly')),
    planned_month         INTEGER CHECK (planned_month BETWEEN 1 AND 12),
    usual_technician_id   UUID REFERENCES users (id),
    status                TEXT             NOT NULL CHECK (status IN ('active', 'inactive')),
    technical_notes       TEXT,
    created_at            TIMESTAMPTZ      NOT NULL,
    created_by            UUID             NOT NULL REFERENCES users (id),
    updated_at            TIMESTAMPTZ      NOT NULL,
    updated_by            UUID             NOT NULL REFERENCES users (id),
    -- Both coordinates or neither
    CHECK ((latitude IS NULL) = (longitude IS NULL))
);

CREATE INDEX installations_customer_id_idx ON installations (customer_id);
