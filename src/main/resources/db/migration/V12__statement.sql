-- Statements. Taking a person's statement binds each of their claims that counts at that moment to
-- the figure it has then (stated = TRUE, stated_due = that figure, null when it had none): the claim
-- then shows and totals that figure until the next statement rebinds the person's counting claims
-- and leaves the others unbound (stated = FALSE, live again). A settled claim's frozen figure wins.
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(14,2);
-- Per person: how many statements were taken, the last one's due-total (null when it was n/a) and its
-- date (the sheet's today when it was taken).
ALTER TABLE person ADD COLUMN statement_count BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE person ADD COLUMN stated_total DECIMAL(14,2);
ALTER TABLE person ADD COLUMN statement_date DATE;
