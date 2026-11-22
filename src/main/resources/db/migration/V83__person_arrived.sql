-- The sheet's today on which a transferred person arrived on their sheet (null: never transferred); the last transfer
-- sets it. A transfer can be undone on that day only.
ALTER TABLE person ADD COLUMN arrived_on DATE;
