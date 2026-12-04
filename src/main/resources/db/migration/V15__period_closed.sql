-- A period can be closed: its due-total is fixed (in cents) at the moment it is closed, and no claim dated
-- inside it can be added, edited, opened, settled or voided.
ALTER TABLE period ADD COLUMN closed BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE period ADD COLUMN closed_total BIGINT;
