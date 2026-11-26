-- A closed period keeps the due-total it had when it was closed (closed_total); later rate changes do not
-- alter it. No claim dated in a closed period can be added, edited, opened, settled or voided.
ALTER TABLE period ADD COLUMN closed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE period ADD COLUMN closed_total DECIMAL(14,2);
