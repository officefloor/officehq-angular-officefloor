-- A steward may waive an open or pending claim's late charge, once: the sheet's today when it was waived
-- (null while not waived). A waived claim bears no late charge from then on.
ALTER TABLE claim ADD COLUMN waived_on DATE;
