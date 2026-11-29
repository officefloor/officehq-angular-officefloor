-- A period can be closed: its due-total is fixed at that moment (closed_total) and no claim dated
-- inside it can be added, edited, opened, settled or voided any more.
ALTER TABLE period ADD COLUMN closed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE period ADD COLUMN closed_total DECIMAL(15, 2);
ALTER TABLE period ADD COLUMN closed_by VARCHAR(200);
