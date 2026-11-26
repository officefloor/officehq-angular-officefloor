-- The signed-in user who last edited a claim (claim form or inline amount). NULL when never edited.
-- Like its opener, the user who last edited a claim cannot settle or approve it (four eyes).
ALTER TABLE claim ADD COLUMN edited_by VARCHAR(200);
