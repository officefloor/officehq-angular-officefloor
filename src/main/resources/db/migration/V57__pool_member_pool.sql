-- A pool's member may be another pool on the sheet instead of a person (person_id then null). A pool is
-- a member of at most one pool, never contains itself through any chain, and a chain of pools is at
-- most three deep (checked when a member is added).
ALTER TABLE pool_member ALTER COLUMN person_id SET NULL;
ALTER TABLE pool_member ADD COLUMN member_pool_id BIGINT NULL REFERENCES pool (id) ON DELETE CASCADE;
ALTER TABLE pool_member ADD CONSTRAINT pool_member_pool_unique UNIQUE (member_pool_id);
