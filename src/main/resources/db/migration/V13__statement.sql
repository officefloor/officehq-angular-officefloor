-- Statements. Taking a person's statement binds each of their counting claims to the due it shows then
-- (stated_due; NULL when it was n/a) until their next statement rebinds them; a claim not counting then is
-- left unbound (stated FALSE, live). The person keeps how many statements were taken, and the last one's
-- due-total (as shown: two decimals or n/a) and date (the sheet's today then).
ALTER TABLE claim ADD COLUMN stated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(16, 2);
ALTER TABLE person ADD COLUMN statement_count INT NOT NULL DEFAULT 0;
ALTER TABLE person ADD COLUMN statement_total VARCHAR(20);
ALTER TABLE person ADD COLUMN statement_date DATE;
