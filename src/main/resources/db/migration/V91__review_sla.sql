-- Review SLA (days; NULL: none, not dated): a REVIEW claim whose review day (the sheet's today when it went to
-- REVIEW, from its status log) plus these days is before the sheet's today is review-late.
ALTER TABLE sheet ADD COLUMN review_sla_days INT;
