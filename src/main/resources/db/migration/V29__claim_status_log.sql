-- A claim's status log: one line per status it has had, oldest first, each
-- "<STATUS> by <user> on <sheet's today> due=<due as computed then>". Existing claims start empty.
ALTER TABLE claim ADD COLUMN status_log VARCHAR(1000000) DEFAULT '' NOT NULL;
