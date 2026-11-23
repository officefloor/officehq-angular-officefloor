-- A closed period: closed is true once it was closed, and closed_total holds its due-total at that
-- moment, shown from then on instead of its live figure. No claim dated in a closed period can be
-- added, edited, opened, settled or voided.
ALTER TABLE period ADD COLUMN closed BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE period ADD COLUMN closed_total DECIMAL(14, 2);
