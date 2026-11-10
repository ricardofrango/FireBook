-- Extinguisher registry (MVP-003, REQUIREMENTS section 4.4). One row per physical extinguisher, kept forever:
-- it is never deleted, and moving it to another installation changes installation_id and records an event.

CREATE TABLE extinguishers (
    id                   UUID PRIMARY KEY,
    installation_id      UUID          NOT NULL REFERENCES installations (id),
    -- The number painted or stuck on the extinguisher, unique among the installation's extinguishers in service
    number               TEXT          NOT NULL,
    registry_number      TEXT,
    serial_number        TEXT,
    brand                TEXT,
    agent                TEXT          NOT NULL CHECK (agent IN ('powder_abc', 'powder_bc', 'co2', 'water', 'water_additive', 'foam', 'other')),
    agent_description    TEXT,
    capacity             NUMERIC(8, 2),
    capacity_unit        TEXT          CHECK (capacity_unit IN ('kg', 'l')),
    pressure_bar         NUMERIC(6, 2),
    tare_kg              NUMERIC(8, 2),
    nominal_charge_kg    NUMERIC(8, 2),
    expected_weight_kg   NUMERIC(8, 2),
    manufactured_on      DATE,
    in_service_on        DATE,
    last_hydraulic_test_on DATE,
    last_charge_on       DATE,
    building             TEXT,
    block                TEXT,
    floor                TEXT,
    zone                 TEXT,
    location_detail      TEXT,
    notes                TEXT,
    -- "Transferred" is not a status of the row: the row moves, and the source installation shows it from the events
    registry_status      TEXT          NOT NULL CHECK (registry_status IN ('active', 'removed', 'replaced', 'scrapped')),
    replaces_id          UUID REFERENCES extinguishers (id),
    replaced_by_id       UUID REFERENCES extinguishers (id),
    created_at           TIMESTAMPTZ   NOT NULL,
    created_by           UUID          NOT NULL REFERENCES users (id),
    updated_at           TIMESTAMPTZ   NOT NULL,
    updated_by           UUID          NOT NULL REFERENCES users (id),
    CHECK ((agent = 'other') = (agent_description IS NOT NULL)),
    CHECK ((capacity IS NULL) = (capacity_unit IS NULL))
);

CREATE INDEX extinguishers_installation_id_idx ON extinguishers (installation_id);

-- Visible numbers can be reused once an extinguisher is replaced or scrapped (the new one often takes its place)
CREATE UNIQUE INDEX extinguishers_number_key ON extinguishers (installation_id, lower(number))
    WHERE registry_status IN ('active', 'removed');

-- A serial number identifies one physical extinguisher
CREATE UNIQUE INDEX extinguishers_serial_number_key ON extinguishers (lower(serial_number)) WHERE serial_number IS NOT NULL;

-- Every registry change, for history and for "Transferido" in the installation it left (REQUIREMENTS sections 9 and 13)
CREATE TABLE extinguisher_events (
    id                       UUID PRIMARY KEY,
    extinguisher_id          UUID        NOT NULL REFERENCES extinguishers (id),
    type                     TEXT        NOT NULL CHECK (type IN ('removed', 'reactivated', 'scrapped', 'replaced', 'transferred')),
    reason                   TEXT,
    from_installation_id     UUID REFERENCES installations (id),
    to_installation_id       UUID REFERENCES installations (id),
    related_extinguisher_id  UUID REFERENCES extinguishers (id),
    occurred_at              TIMESTAMPTZ NOT NULL,
    occurred_by              UUID        NOT NULL REFERENCES users (id)
);

CREATE INDEX extinguisher_events_extinguisher_id_idx ON extinguisher_events (extinguisher_id, occurred_at);
CREATE INDEX extinguisher_events_from_installation_idx ON extinguisher_events (from_installation_id) WHERE type = 'transferred';
