-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to claims
-- added after it was saved. Claims and forward-only rates take their place from one sequence: a claim's
-- added_seq is taken when it is added; a forward-only rate's forward_seq when it is saved (null: the rate
-- applies to every claim). A claim sees a forward-only rate only when its added_seq is above the rate's.
CREATE SEQUENCE claim_added_seq START WITH 1;
ALTER TABLE claim ADD COLUMN added_seq BIGINT DEFAULT NEXT VALUE FOR claim_added_seq NOT NULL;
ALTER TABLE grade_rate ADD COLUMN forward_seq BIGINT;
ALTER TABLE grade_rate_version ADD COLUMN forward_seq BIGINT;
ALTER TABLE grade_rate_history ADD COLUMN forward_seq BIGINT;
