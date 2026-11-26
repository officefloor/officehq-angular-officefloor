-- Cut history: each period whose to-date is on or before the sheet's today shows each pool member's cut as it stood
-- at the end of that period. The pot is recorded per sheet's today it was set on (the latest set that day wins; NULL
-- records "none"); the pot on a day is the one set on the latest day on or before it, none before the first. A pool,
-- a pool membership, a crew and a crew membership record the sheet's today they were added on (NULL: made before
-- this change, counted as always there).
CREATE TABLE pot_history (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    set_on DATE NOT NULL,
    pot DECIMAL(19, 2),
    CONSTRAINT pot_history_key PRIMARY KEY (sheet_id, set_on)
);
INSERT INTO pot_history (sheet_id, set_on, pot) SELECT id, DATE '0001-01-01', pot FROM sheet WHERE pot IS NOT NULL;
ALTER TABLE pool ADD COLUMN added_on DATE;
ALTER TABLE pool_member ADD COLUMN added_on DATE;
ALTER TABLE crew ADD COLUMN added_on DATE;
ALTER TABLE crew_member ADD COLUMN added_on DATE;
