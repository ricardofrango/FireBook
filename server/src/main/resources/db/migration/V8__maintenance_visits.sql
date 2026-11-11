-- Maintenance visits (MVP-007, REQUIREMENTS sections 6 and 7).

-- Workshops a technician chooses when opening a visit (decision 6). Configuration: more can be added later.
CREATE TABLE workshops (
    id            UUID PRIMARY KEY,
    kind          TEXT    NOT NULL CHECK (kind IN ('fixed', 'mobile')),
    name          TEXT    NOT NULL,
    address       TEXT,
    license_plate TEXT,
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order    INT     NOT NULL DEFAULT 0
);

INSERT INTO workshops (id, kind, name, address, license_plate, sort_order) VALUES
    ('0b6f2a51-6c55-4d36-9a6e-0a0c2b6f0001', 'fixed', 'Oficina fixa', 'Quinta Dr. Beirão, Lote 14, Loja R/C, 6000-140 Castelo Branco', NULL, 1),
    ('0b6f2a51-6c55-4d36-9a6e-0a0c2b6f0002', 'mobile', 'Oficina móvel', NULL, '70-LA-05', 2);

-- Rejection reasons the technician picks from (REQUIREMENTS section 7.5.1). A starting list to confirm against the
-- NP 4413:2019 criteria the company applies (decision 12); blocking reasons make APV unavailable.
CREATE TABLE rejection_reasons (
    code       TEXT PRIMARY KEY,
    name       TEXT    NOT NULL,
    component  TEXT,
    blocking   BOOLEAN NOT NULL DEFAULT TRUE,
    active     BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT     NOT NULL DEFAULT 0
);

INSERT INTO rejection_reasons (code, name, component, sort_order) VALUES
    ('container_corrosion', 'Corrosão no recipiente', 'Recipiente', 1),
    ('container_damage', 'Recipiente amolgado ou deformado', 'Recipiente', 2),
    ('gauge_damaged', 'Manómetro danificado', 'Manómetro', 3),
    ('pressure_out_of_range', 'Pressão fora dos limites', 'Manómetro', 4),
    ('hose_damaged', 'Mangueira danificada ou obstruída', 'Mangueira', 5),
    ('valve_damaged', 'Válvula ou manípulo danificados', 'Válvula', 6),
    ('charge_out_of_tolerance', 'Peso fora da tolerância de carga', 'Agente extintor', 7),
    ('agent_compacted', 'Agente extintor compactado ou contaminado', 'Agente extintor', 8),
    ('markings_illegible', 'Marcação ou rótulo ilegível', 'Rótulo', 9),
    ('no_ce_mark', 'Sem marcação CE', 'Recipiente', 10),
    ('hydraulic_test_failed', 'Prova hidráulica não aprovada', 'Recipiente', 11),
    ('end_of_life', 'Fim de vida útil', 'Recipiente', 12),
    ('other', 'Outro', NULL, 13);

CREATE TABLE maintenance_visits (
    id                    UUID PRIMARY KEY,
    installation_id       UUID        NOT NULL REFERENCES installations (id),
    status                TEXT        NOT NULL CHECK (status IN ('in_progress', 'submitted')),
    workshop_id           UUID        NOT NULL REFERENCES workshops (id),
    technician_id         UUID        NOT NULL REFERENCES users (id),
    opened_at             TIMESTAMPTZ NOT NULL,
    visit_date            DATE        NOT NULL,
    contacts_confirmed    BOOLEAN     NOT NULL,
    submitted_at          TIMESTAMPTZ,
    submitted_by          UUID REFERENCES users (id),
    -- Signatures are SVG path data, drawn in a 600×200 box
    technician_signature  TEXT,
    coordinator_signature TEXT,
    coordinator_name      TEXT,
    customer_signature    TEXT,
    customer_name         TEXT,
    updated_at            TIMESTAMPTZ NOT NULL,
    updated_by            UUID        NOT NULL REFERENCES users (id),
    CHECK ((status = 'submitted') = (submitted_at IS NOT NULL))
);

-- At most one visit in progress per installation
CREATE UNIQUE INDEX maintenance_visits_in_progress_key ON maintenance_visits (installation_id) WHERE status = 'in_progress';
CREATE INDEX maintenance_visits_installation_idx ON maintenance_visits (installation_id, visit_date DESC);

-- What was recorded for each extinguisher of a visit. Checks, conditions, operations, and rejections are JSON.
CREATE TABLE visit_extinguishers (
    visit_id               UUID          NOT NULL REFERENCES maintenance_visits (id),
    extinguisher_id        UUID          NOT NULL REFERENCES extinguishers (id),
    sort_order             INT           NOT NULL,
    added_on_site          BOOLEAN       NOT NULL DEFAULT FALSE,
    planned_operations     TEXT          NOT NULL DEFAULT '[]',
    pressure_bar           NUMERIC(6, 2),
    final_weight_kg        NUMERIC(8, 2),
    powder_batch           TEXT,
    last_hydraulic_test_on DATE,
    last_charge_on         DATE,
    checks                 TEXT          NOT NULL DEFAULT '{}',
    conditions             TEXT          NOT NULL DEFAULT '{}',
    conditions_note        TEXT,
    operations             TEXT          NOT NULL DEFAULT '[]',
    replaced_parts         TEXT,
    observations           TEXT,
    result                 TEXT CHECK (result IN ('approved', 'rejected')),
    rejections             TEXT          NOT NULL DEFAULT '[]',
    operational_on_site    BOOLEAN,
    outcome                TEXT CHECK (outcome IN ('not_found', 'inaccessible', 'removed_to_workshop', 'replaced')),
    replaced_by            UUID REFERENCES extinguishers (id),
    updated_at             TIMESTAMPTZ,
    updated_by             UUID REFERENCES users (id),
    PRIMARY KEY (visit_id, extinguisher_id),
    CHECK (result IS NULL OR outcome IS NULL),
    -- A replacement, and only a replacement, names the extinguisher that replaces this one
    CHECK ((outcome IS NOT DISTINCT FROM 'replaced') = (replaced_by IS NOT NULL))
);

CREATE INDEX visit_extinguishers_extinguisher_idx ON visit_extinguishers (extinguisher_id);
