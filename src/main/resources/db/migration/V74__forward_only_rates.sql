-- Forward-only rates. One sequence orders when claims are added and when rates are set, across every
-- sheet: a claim takes the next value when it is added (by any path), a rate set the next value when it
-- is saved. A rate saved with a from-date on or after the sheet's today is forward-only: it applies only
-- to claims added after it was saved (a higher added_seq than its seq); claims already on the sheet keep
-- the rates that applied to them (the earlier versions of the same grade and from-date).
CREATE SEQUENCE added_seq START WITH 1;
ALTER TABLE claim ADD COLUMN added_seq BIGINT DEFAULT NEXT VALUE FOR added_seq;
ALTER TABLE rate_log ADD COLUMN seq BIGINT DEFAULT NEXT VALUE FOR added_seq;
ALTER TABLE rate_log ADD COLUMN forward BOOLEAN DEFAULT FALSE NOT NULL;

-- The day each person snapshot's move of the sheet's today went to: the view of the sheet as of a date
-- shows only the snapshots of moves made to a today on or before it.
ALTER TABLE person_snapshot ADD COLUMN moved_to DATE;
