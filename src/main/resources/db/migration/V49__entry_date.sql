-- Entry date: while set (NULL: off), the date a new claim takes when its date is left blank, in place of the
-- sheet's today (the claim form, the quick-add bar, a pasted line and a correction).
ALTER TABLE sheet ADD COLUMN entry_date DATE;
