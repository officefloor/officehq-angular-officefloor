-- A statement of a person: taking one records the person's due-total at that moment and binds each
-- of their claims that counts (open or settled) to the figure it has then. The person keeps how many
-- statements were taken, the last one's due-total (two decimals, or n/a) and its date (the sheet's
-- today when it was taken). A claim's stated flag says it is bound; stated_due is the figure it is
-- bound to (null when it had none, n/a). The next statement rebinds the person's counting claims and
-- leaves the others unbound (live again).
ALTER TABLE person ADD COLUMN statement_count INT DEFAULT 0 NOT NULL;
ALTER TABLE person ADD COLUMN stated_total VARCHAR(20);
ALTER TABLE person ADD COLUMN statement_date DATE;
ALTER TABLE claim ADD COLUMN stated BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE claim ADD COLUMN stated_due DECIMAL(14, 2);
