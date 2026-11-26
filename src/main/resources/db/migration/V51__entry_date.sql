-- The sheet's entry date: while set, the default date of a new claim (the claim form, the quick-add bar, a pasted
-- line with a blank date and a correction) instead of the sheet's today. NULL (blank) means off. Not dated.
ALTER TABLE sheet ADD COLUMN entry_date DATE;
