-- A statement binds a claim's due as shown, late charge included (stated_whole): while bound, the claim shows and
-- totals stated_due as it is, with no late charge (or floor) worked out on top. Claims bound before this keep their
-- bound figure under a live late charge until their statement is cancelled or the next one rebinds them.
ALTER TABLE claim ADD COLUMN stated_whole BOOLEAN NOT NULL DEFAULT FALSE;
