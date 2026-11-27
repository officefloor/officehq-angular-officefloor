-- Closing a period: closed is true from then on, and closed_total holds its due-total at the moment
-- it was closed (later rate changes do not alter it). No claim dated inside a closed period can be
-- added, edited, opened, settled or voided (the server keeps this).
ALTER TABLE period ADD COLUMN closed BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE period ADD COLUMN closed_total DECIMAL(14, 2);
