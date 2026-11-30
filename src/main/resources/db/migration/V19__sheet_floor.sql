-- The floor: a claim's live due (worked from its grade's rate) is at least the sheet's floor (two
-- decimals). A settled claim's frozen figure, a figure bound by a statement and a closed period's
-- fixed total keep what they were.
ALTER TABLE sheet ADD COLUMN floor DECIMAL(15, 2) DEFAULT 1.00 NOT NULL;
