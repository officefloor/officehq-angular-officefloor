-- The review SLA: whole days a claim may stay in REVIEW past its review day (the sheet's today when it went
-- to REVIEW) before it shows as review-late. Not dated; NULL (blank) is none.
ALTER TABLE sheet ADD COLUMN review_sla INT;
