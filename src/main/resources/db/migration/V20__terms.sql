-- A sheet's terms in days: a claim's due-by is its date plus the terms. Starts at 14.
ALTER TABLE sheet ADD COLUMN terms_days INT DEFAULT 14 NOT NULL CHECK (terms_days >= 0);
