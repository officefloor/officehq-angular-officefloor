-- A statement binds a claim's due as shown, late charge included: while bound, the late charge no longer
-- follows the sheet's today. Figures bound before this change were bound before their late charge (FALSE),
-- so their charge keeps following today until the next statement.
ALTER TABLE claim ADD COLUMN stated_charged BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.claim ADD COLUMN stated_charged BOOLEAN DEFAULT FALSE NOT NULL;
