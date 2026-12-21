-- Technician in charge profile, users' NIF and saved signatures, and who signed each visit as technician in charge and coordinator.

ALTER TABLE users DROP CONSTRAINT users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('administrator', 'coordinator_technician', 'technician_in_charge', 'maintenance_technician', 'administrative'));

-- Portuguese tax number; the Termo prints the technician in charge's. Signature is SVG path data (600x200 box).
ALTER TABLE users ADD COLUMN nif       TEXT;
ALTER TABLE users ADD COLUMN signature TEXT;

-- Chosen when the visit is concluded; empty for a visit concluded before this migration
ALTER TABLE maintenance_visits ADD COLUMN technician_in_charge_id UUID REFERENCES users (id);
ALTER TABLE maintenance_visits ADD COLUMN coordinator_id          UUID REFERENCES users (id);
