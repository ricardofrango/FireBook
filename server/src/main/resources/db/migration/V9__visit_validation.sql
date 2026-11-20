-- Validation of maintenance visits (REQUIREMENTS sections 3.2, 5.1, 9, and 13): a coordinator or an administrator
-- validates a submitted visit, correcting it first if needed, and only then does the registry follow it.

ALTER TABLE maintenance_visits
    DROP CONSTRAINT maintenance_visits_status_check,
    DROP CONSTRAINT maintenance_visits_check,
    ADD COLUMN validated_at TIMESTAMPTZ,
    ADD COLUMN validated_by UUID REFERENCES users (id);

ALTER TABLE maintenance_visits
    ADD CONSTRAINT maintenance_visits_status_check CHECK (status IN ('in_progress', 'submitted', 'validated')),
    ADD CONSTRAINT maintenance_visits_submitted_check CHECK ((status = 'in_progress') = (submitted_at IS NULL)),
    ADD CONSTRAINT maintenance_visits_validated_check CHECK ((status = 'validated') = (validated_at IS NOT NULL));

CREATE INDEX maintenance_visits_status_idx ON maintenance_visits (status, submitted_at);

-- Changes made to an extinguisher's record after the visit was submitted: who, when, why, and what it said before.
CREATE TABLE visit_corrections (
    id              UUID PRIMARY KEY,
    visit_id        UUID        NOT NULL REFERENCES maintenance_visits (id),
    extinguisher_id UUID        NOT NULL REFERENCES extinguishers (id),
    reason          TEXT        NOT NULL,
    corrected_at    TIMESTAMPTZ NOT NULL,
    corrected_by    UUID        NOT NULL REFERENCES users (id),
    -- The record before the correction, as JSON
    previous_record TEXT        NOT NULL
);

CREATE INDEX visit_corrections_visit_idx ON visit_corrections (visit_id, corrected_at);
