-- A steward's flag on a person: a reason and an until date (null = not flagged). While the sheet's today is on or
-- before the until date the person is flagged: their row shows the reason and only a steward may open their claims.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE person ADD COLUMN flag_until DATE;
ALTER TABLE ASOF.person ADD COLUMN flag_reason VARCHAR(500);
ALTER TABLE ASOF.person ADD COLUMN flag_until DATE;
