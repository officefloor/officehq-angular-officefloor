-- History for a pool member's cut at the end of each past period: the day each pool, pool membership,
-- crew and crew membership was added (the sheet's today then). Anything stored before this history
-- began counts as added at the beginning of time (0001-01-01).
ALTER TABLE pool ADD COLUMN added_on DATE DEFAULT DATE '0001-01-01' NOT NULL;
ALTER TABLE pool_member ADD COLUMN added_on DATE DEFAULT DATE '0001-01-01' NOT NULL;
ALTER TABLE crew ADD COLUMN added_on DATE DEFAULT DATE '0001-01-01' NOT NULL;
ALTER TABLE crew_member ADD COLUMN added_on DATE DEFAULT DATE '0001-01-01' NOT NULL;
