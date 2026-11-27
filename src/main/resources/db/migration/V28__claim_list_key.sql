-- A claim's place in its person's list, newest first: a new claim, and a claim moved to another person,
-- takes the next key on the store, so a moved claim lists first under its new person whatever its date.
ALTER TABLE claim ADD COLUMN list_key BIGINT;
UPDATE claim SET list_key = id;
