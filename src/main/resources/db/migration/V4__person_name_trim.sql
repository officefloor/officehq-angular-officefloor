-- Names are stored without surrounding spaces; unique per sheet ignoring case (checked by the app).
UPDATE person SET name = TRIM(name) WHERE name <> TRIM(name);
