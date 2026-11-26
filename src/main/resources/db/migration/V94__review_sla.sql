-- The sheet's review SLA: a whole number of days, NULL for none. Not dated. A REVIEW claim whose review day (the
-- sheet's today when it went to REVIEW) plus the SLA is before the sheet's today is review-late.
ALTER TABLE sheet ADD COLUMN review_sla INTEGER;
