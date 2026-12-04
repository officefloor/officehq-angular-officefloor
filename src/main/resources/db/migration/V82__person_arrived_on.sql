-- The sheet-today a transfer brought the person to this sheet (null: did not arrive by transfer).
ALTER TABLE person ADD COLUMN arrived_on DATE;
