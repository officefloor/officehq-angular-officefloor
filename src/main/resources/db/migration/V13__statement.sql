-- A person's statements: how many were taken, and the last one's due-total (NULL = n/a) and date.
ALTER TABLE person ADD COLUMN statement_count INT NOT NULL DEFAULT 0;
ALTER TABLE person ADD COLUMN stated_total DECIMAL(14,2);
ALTER TABLE person ADD COLUMN statement_date DATE;
-- A claim bound by its person's last statement shows and totals stated_due (NULL = n/a) instead of its
-- live figure, until the next statement rebinds or releases it. A settled claim's settled_due wins.
ALTER TABLE claim ADD COLUMN stated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(14,2);
