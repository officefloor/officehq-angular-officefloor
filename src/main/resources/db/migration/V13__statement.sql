-- Statements: a claim bound at a person's last statement keeps the figure it had then (stated_due_cents,
-- NULL when it had none) until their next statement; a person keeps how many statements they have had,
-- the last one's due-total in cents (NULL when n/a) and the sheet's today it was taken on.
ALTER TABLE claim ADD COLUMN stated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE claim ADD COLUMN stated_due_cents BIGINT;
ALTER TABLE person ADD COLUMN statement_count INT NOT NULL DEFAULT 0;
ALTER TABLE person ADD COLUMN stated_total_cents BIGINT;
ALTER TABLE person ADD COLUMN statement_date DATE;
