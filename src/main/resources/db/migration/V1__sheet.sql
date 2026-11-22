-- A sheet: everything in the app is kept per sheet, keyed by the id a user types to load it.
CREATE TABLE sheet (
  id         VARCHAR(200) PRIMARY KEY,
  created_by VARCHAR(200) NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
