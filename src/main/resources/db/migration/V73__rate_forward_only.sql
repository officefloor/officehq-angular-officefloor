-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to claims added after
-- it was saved. after_claim is the highest claim id in the store when it was saved (0 when there was none): the rate
-- applies to a claim only when the claim's id is above it. NULL: the rate applies to every claim. Kept with each
-- version, so a claim on the sheet before a forward-only version keeps the version that applied to it.
ALTER TABLE rate ADD COLUMN after_claim BIGINT;
ALTER TABLE rate_version ADD COLUMN after_claim BIGINT;
