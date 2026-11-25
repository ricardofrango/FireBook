-- Offline visits (REQUIREMENTS sections 11 and 19): each extinguisher's record in a visit carries a version that goes
-- up by one on every change, so a save from a device can say which version it was based on (If-Match) and a stale one
-- is refused with 409 visit_changed instead of overwriting a newer record.

ALTER TABLE visit_extinguishers ADD COLUMN version INT NOT NULL DEFAULT 0;
