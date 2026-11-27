-- Names are stored without surrounding spaces; uniqueness per sheet (ignoring case) is checked by the server.
UPDATE person SET name = TRIM(name) WHERE name <> TRIM(name);
