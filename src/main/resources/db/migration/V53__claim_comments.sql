-- A claim's comments, oldest first, one per line: "<user> on <sheet today>: <text>"; '' when none.
ALTER TABLE claim ADD COLUMN comments VARCHAR(1000000) DEFAULT '' NOT NULL;
