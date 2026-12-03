-- The sheet whose rates apply where this sheet has none in force (not dated); null: none.
-- Kept on the sheet's own row and outside the as-of snapshots: an as-of view still shows the parent.
ALTER TABLE sheet ADD COLUMN parent VARCHAR(200);
