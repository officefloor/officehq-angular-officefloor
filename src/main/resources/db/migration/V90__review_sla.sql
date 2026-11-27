-- The review SLA (whole days; NULL = none; not dated): a REVIEW claim whose review day plus it is before the
-- sheet's today is late for review.
ALTER TABLE sheet ADD COLUMN review_sla INT;
ALTER TABLE ASOF.sheet ADD COLUMN review_sla INT;
-- The sheet's today when a claim went to REVIEW (NULL when it never did).
ALTER TABLE claim ADD COLUMN review_day DATE;
ALTER TABLE ASOF.claim ADD COLUMN review_day DATE;
