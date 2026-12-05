-- A forward-only rate: one saved with a from-date on or after the sheet's today applies only to claims added
-- after it was saved. forward_after holds the highest claim id in the store when it was saved (NULL: the rate
-- applies to every claim). A claim is added after it when its added mark is above that.
ALTER TABLE rate ADD COLUMN forward_after BIGINT;
ALTER TABLE rate_version ADD COLUMN forward_after BIGINT;
-- A claim's added mark: where it stands among rate saves (NULL: its own id). A copy of a claim on a cloned sheet
-- keeps the mark of the claim it copies, so the clone's forward-only rates apply to the same claims.
ALTER TABLE claim ADD COLUMN added_mark BIGINT;
