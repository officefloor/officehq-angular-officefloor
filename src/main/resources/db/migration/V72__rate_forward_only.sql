-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to claims
-- added after it was saved. Claims are ordered by when they were added: their added_seq, else (null) their
-- id (ids only grow; a cloned claim keeps the original's order in added_seq). A forward-only rate version
-- keeps the highest claim id there was when it was saved (after_seq) and applies only to claims whose
-- order is above it; claims added before keep the rates that applied to them (the older versions, or none).
-- Null after_seq: the version applies to every claim.
ALTER TABLE claim ADD COLUMN added_seq BIGINT;
ALTER TABLE rate ADD COLUMN after_seq BIGINT;
ALTER TABLE rate_version ADD COLUMN after_seq BIGINT;
