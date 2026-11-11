-- Maintenance planning (MVP-006, REQUIREMENTS section 5). Until maintenance visits are recorded in the application,
-- the office types the date of each installation's last maintenance, and the next one is counted from it.
ALTER TABLE installations ADD COLUMN last_maintenance_on DATE;
