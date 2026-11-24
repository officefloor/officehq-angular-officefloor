-- The sheet's today on which a transferred person arrived on their sheet (null: did not arrive by transfer).
ALTER TABLE person ADD COLUMN arrived_on DATE;
