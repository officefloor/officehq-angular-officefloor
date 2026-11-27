-- Statements. Taking a person's statement records their due-total then and the sheet's today, and
-- binds every claim of theirs that counts (OPEN or SETTLED) to its figure then: stated is true and
-- stated_due holds that figure (null when it was n/a). Their other claims are unbound (stated false,
-- live again). A bound claim shows and totals stated_due until the next statement; a settled claim's
-- settled_due still comes first.
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(14, 2);
-- The person's number of statements, and the last one's due-total (null when it was n/a) and date
-- (null until the first statement).
ALTER TABLE person ADD COLUMN statement_count INT DEFAULT 0 NOT NULL;
ALTER TABLE person ADD COLUMN stated_total DECIMAL(14, 2);
ALTER TABLE person ADD COLUMN statement_date DATE;
