-- Maintenance report PDFs (MVP-012): numbering and the report of each validated visit.

-- Numbering series, seeded from configuration when the server starts
CREATE TABLE report_series (
    code     TEXT    PRIMARY KEY,
    prefix   TEXT    NOT NULL,
    yearly   BOOLEAN NOT NULL,
    official BOOLEAN NOT NULL
);

-- Last number given in each series and year (year 0 for a series that does not restart each year)
CREATE TABLE report_counters (
    series      TEXT NOT NULL REFERENCES report_series (code),
    year        INT  NOT NULL,
    last_number INT  NOT NULL,
    PRIMARY KEY (series, year)
);

-- One row per report. The snapshot freezes every value printed on it; the file columns stay empty until the PDF is stored.
CREATE TABLE visit_reports (
    id               UUID PRIMARY KEY,
    visit_id         UUID        NOT NULL REFERENCES maintenance_visits (id),
    version          INT         NOT NULL DEFAULT 1,
    series           TEXT        NOT NULL REFERENCES report_series (code),
    year             INT         NOT NULL,
    number           INT         NOT NULL,
    display_number   TEXT        NOT NULL,
    issued_at        TIMESTAMPTZ NOT NULL,
    issued_by        UUID        NOT NULL REFERENCES users (id),
    snapshot         JSONB       NOT NULL,
    renderer_version INT         NOT NULL,
    file_key         TEXT,
    file_size        BIGINT,
    file_sha256      TEXT,
    UNIQUE (visit_id, version),
    UNIQUE (series, year, number)
);
