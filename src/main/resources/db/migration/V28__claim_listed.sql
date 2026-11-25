-- Reassigning claims: a claim's place in its person's list (newest first) is kept in `listed`, so a claim moved
-- to another person is listed as that person's newest claim whatever its id or date. A new claim, and a claim
-- just moved, takes the sheet's next value.
ALTER TABLE claim ADD COLUMN listed BIGINT;
UPDATE claim SET listed = id;
