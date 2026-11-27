-- A steward can waive an OPEN or PENDING claim's late charge: a waived claim bears no late charge from then on,
-- whatever its overdue state. A claim is waived once.
ALTER TABLE claim ADD COLUMN waived BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.claim ADD COLUMN waived BOOLEAN DEFAULT FALSE NOT NULL;
