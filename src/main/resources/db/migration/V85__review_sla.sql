-- The sheet's review SLA in whole days (null: none). Not dated. A REVIEW claim whose review day plus
-- the SLA is before the sheet's today is review-late.
ALTER TABLE sheet ADD COLUMN review_sla INTEGER;
-- The sheet's today when the claim last went to REVIEW (null: never).
ALTER TABLE claim ADD COLUMN review_day DATE;
