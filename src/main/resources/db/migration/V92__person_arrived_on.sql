-- The sheet-today on which a person arrived on their sheet by transfer (null for anyone else).
ALTER TABLE person ADD COLUMN arrived_on DATE;
