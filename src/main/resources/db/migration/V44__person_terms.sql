-- A person's own terms (whole days; NULL = none): a claim's due-by is fixed at creation from the person's own
-- terms, else their grade's terms, else the sheet's terms, each as in force on the claim's date.
ALTER TABLE person ADD COLUMN terms_days INT;
