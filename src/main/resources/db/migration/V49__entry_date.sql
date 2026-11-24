-- The entry date (NULL: off): while set, a new claim's date defaults to it instead of the sheet's today.
ALTER TABLE sheet ADD COLUMN entry_date DATE;
