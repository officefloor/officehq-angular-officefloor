-- A steward may withdraw a rate's newest version: the version before it applies again, or, with none
-- before it, the rate of that grade and from-date is gone. The history records a withdrawal that leaves
-- no rate as a row marked withdrawn (its rate is not one that applies).
ALTER TABLE grade_rate_history ADD COLUMN withdrawn BOOLEAN DEFAULT FALSE NOT NULL;
