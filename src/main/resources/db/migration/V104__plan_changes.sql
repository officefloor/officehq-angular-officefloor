-- A plan's amount can be changed. changes holds the changes, oldest first, as day=amount (the sheet's today the
-- change was made on, then the new amount), comma separated. amount always holds the current amount, which the
-- claims generated from then on take; claims already generated keep theirs.
ALTER TABLE person_plan ADD COLUMN changes VARCHAR(1000000) DEFAULT '' NOT NULL;
ALTER TABLE ASOF.person_plan ADD COLUMN changes VARCHAR(1000000) DEFAULT '' NOT NULL;
