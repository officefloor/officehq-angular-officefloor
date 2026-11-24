-- A pool's member may be another pool of the same sheet instead of a person (person_id NULL,
-- member_pool_id set). A pool is a member of at most one pool, never contains itself through any
-- chain, and a chain of pools is at most three deep. A member pool has no pot of its own: its pot
-- is its cut in the pool above.
ALTER TABLE pool_member ALTER COLUMN person_id SET NULL;
ALTER TABLE pool_member ADD COLUMN member_pool_id BIGINT REFERENCES pool (id);
ALTER TABLE pool_member ADD CONSTRAINT pool_member_one_parent UNIQUE (member_pool_id);
ALTER TABLE pool_member ADD CONSTRAINT pool_member_kind CHECK ((person_id IS NULL) <> (member_pool_id IS NULL));
