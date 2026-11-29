-- For a person who arrived by transfer: the sheet's today they arrived on and the user who transferred
-- them (null for anyone else), so the transfer can be undone by that user on that day.
ALTER TABLE person ADD COLUMN transferred_on DATE;
ALTER TABLE person ADD COLUMN transferred_by VARCHAR(255);
