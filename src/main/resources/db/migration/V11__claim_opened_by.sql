-- Who opened a claim: the signed-in user who moved it from DRAFT to OPEN. NULL while never opened.
-- That user may not settle the claim (four eyes).
ALTER TABLE claim ADD COLUMN opened_by VARCHAR(255);
