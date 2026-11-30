-- Entry date: while set, it is the default date of a new claim (the claim form, the quick-add bar,
-- a pasted line with a blank date, a correction) in place of the sheet's today. Null: off.
ALTER TABLE sheet ADD COLUMN entry_date DATE;
