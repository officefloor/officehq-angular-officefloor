-- Statements: taking one records the person's due-total and binds each of their claims that counts
-- at that moment to the figure it has then (stated_due; NULL when that figure was n/a). A claim that
-- does not count at a statement is left unbound (stated FALSE, live again). A settled claim's
-- settled_due still takes precedence over a bound figure.
ALTER TABLE claim ADD COLUMN stated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(15, 2);
-- The person's statement count, the last statement's due-total (as shown, n/a included) and its
-- date (the sheet's today when it was taken).
ALTER TABLE person ADD COLUMN statement_count INT NOT NULL DEFAULT 0;
ALTER TABLE person ADD COLUMN stated_total VARCHAR(30);
ALTER TABLE person ADD COLUMN statement_date DATE;
