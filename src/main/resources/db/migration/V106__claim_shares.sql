-- The people a claim is shared with: one "<person id> <share>" line each, in the order added (share is
-- a percent with two decimals). NULL when the claim is shared with nobody.
ALTER TABLE claim ADD COLUMN shares VARCHAR(4000);
