-- The sheet's today on the day a statement was made (null for those made before this was kept: their
-- statement date stands in). A statement taken as of an earlier date is dated that date but made on
-- the sheet's today; a person's statement lines are listed in the order made.
ALTER TABLE statement ADD COLUMN made_on DATE;
