-- Forward-only rates. Every claim takes, when it is added (by any path), the next value of a sequence
-- shared by all sheets: the order claims were added in. A copy of a claim (a cloned sheet, a kept
-- snapshot) keeps its value; moving a claim does not change it.
CREATE SEQUENCE claim_added_seq START WITH 1;
ALTER TABLE claim ADD COLUMN added BIGINT;
UPDATE claim SET added = id;
ALTER SEQUENCE claim_added_seq RESTART WITH 1000000000;
ALTER TABLE claim ALTER COLUMN added SET DEFAULT NEXT VALUE FOR claim_added_seq;
ALTER TABLE claim ALTER COLUMN added SET NOT NULL;
-- A rate saved with a from-date on or after the sheet's today is forward-only: forward_after holds a value
-- of claim_added_seq taken when it was saved, and it applies only to claims added after (added greater).
-- NULL: it applies to every claim.
ALTER TABLE rate ADD COLUMN forward_after BIGINT;
-- A version replaced by a forward-only one keeps applying to the claims added before the replacement:
-- kept_through is the replacement's forward_after (it applies to claims whose added is at most that);
-- NULL: it applies to no claim any longer.
ALTER TABLE rate_version ADD COLUMN forward_after BIGINT;
ALTER TABLE rate_version ADD COLUMN kept_through BIGINT;
