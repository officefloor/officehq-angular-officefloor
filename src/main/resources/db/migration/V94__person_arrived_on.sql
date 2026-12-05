-- The sheet-today on the sheet a person was transferred to when they arrived there (null for anyone who did not
-- arrive by transfer): a steward can undo the transfer on that same sheet-today.
ALTER TABLE person ADD COLUMN arrived_on DATE;
