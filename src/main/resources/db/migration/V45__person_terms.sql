-- A person's own terms in days; NULL when they have none (their grade's or the sheet's serve).
ALTER TABLE person ADD COLUMN terms_days INT NULL CHECK (terms_days IS NULL OR terms_days >= 0);
