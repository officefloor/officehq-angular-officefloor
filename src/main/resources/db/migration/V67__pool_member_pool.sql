-- A pool member may be another pool (member_pool_id) instead of a person (person_id then NULL). A pool is a member
-- of at most one pool; it cannot contain itself through any chain, and a chain of pools is at most three deep.
ALTER TABLE pool_member ALTER COLUMN person_id SET NULL;
ALTER TABLE pool_member ADD COLUMN member_pool_id BIGINT REFERENCES pool (id);
ALTER TABLE pool_member ADD CONSTRAINT pool_member_pool_once UNIQUE (member_pool_id);
