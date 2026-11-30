-- Terms: a claim's due-by is its date plus the sheet's terms (whole days). A claim is overdue when
-- it is OPEN and its due-by is before the sheet's today.
ALTER TABLE sheet ADD COLUMN terms INTEGER DEFAULT 14 NOT NULL;
