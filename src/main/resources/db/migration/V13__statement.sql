-- Statements. Taking a person's statement records their due-total then and binds each of their
-- claims that counts to the due figure it has then: a bound claim (stated) shows and totals
-- stated_due (NULL: n/a) until the person's next statement rebinds or releases it.
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(15, 2);
-- Per person: how many statements were taken, and the last one's due-total (NULL: n/a) and date (the sheet's today then).
ALTER TABLE person ADD COLUMN statement_count INT DEFAULT 0 NOT NULL;
ALTER TABLE person ADD COLUMN stated_total DECIMAL(17, 2);
ALTER TABLE person ADD COLUMN statement_date DATE;
