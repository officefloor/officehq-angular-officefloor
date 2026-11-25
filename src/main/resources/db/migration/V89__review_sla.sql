-- The sheet's review SLA in days (NULL: none; not dated): a REVIEW claim whose review day (the
-- sheet's today when it went to REVIEW) plus the SLA is before the sheet's today is review-late.
ALTER TABLE sheet ADD COLUMN review_sla INT;
