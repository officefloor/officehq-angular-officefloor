-- Forward-only rates. Every claim takes the next value of claim_rate_seq when it is added (added_seq), and a rate
-- saved with a from-date on or after the sheet's today takes the next value too (forward_seq; NULL for a rate
-- that applies to every claim). A forward-only rate applies only to claims whose added_seq is above its
-- forward_seq: the claims added after it was saved. Existing claims and rates are numbered as they stand.
CREATE SEQUENCE claim_rate_seq;
ALTER TABLE claim ADD COLUMN added_seq BIGINT DEFAULT NEXT VALUE FOR claim_rate_seq;
ALTER TABLE ASOF.claim ADD COLUMN added_seq BIGINT;
ALTER TABLE grade_rate ADD COLUMN forward_seq BIGINT;
ALTER TABLE ASOF.grade_rate ADD COLUMN forward_seq BIGINT;
