-- A period can be closed. Closing fixes its due-total (closed_cents) at that moment; no claim dated
-- inside a closed period can then be added, edited, opened, settled or voided.
ALTER TABLE period ADD COLUMN closed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE period ADD COLUMN closed_cents BIGINT;
ALTER TABLE period ADD COLUMN closed_by VARCHAR(200);
