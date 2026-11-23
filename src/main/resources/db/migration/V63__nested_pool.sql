-- A pool's member may be another pool of the sheet (member_pool, its name) instead of a person
-- (person_id null then). A pool is a member of at most one pool, never contains itself through any
-- chain, and a chain of pools is at most three deep.
ALTER TABLE sheet_pool_member DROP PRIMARY KEY;
ALTER TABLE sheet_pool_member ALTER COLUMN person_id DROP NOT NULL;
ALTER TABLE sheet_pool_member ADD COLUMN member_pool VARCHAR(255);
