-- Flag: a steward may flag a person with a reason until a date. While the sheet's today is on or before the until
-- date, the person's row shows the reason and only a steward may open a claim of theirs; after it, nothing.
ALTER TABLE person ADD COLUMN flag_reason VARCHAR(1000);
ALTER TABLE person ADD COLUMN flag_until DATE;
