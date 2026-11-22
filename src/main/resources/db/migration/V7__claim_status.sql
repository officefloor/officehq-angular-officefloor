-- A claim's status: DRAFT when added; DRAFT -> OPEN -> SETTLED, and DRAFT or OPEN -> VOID.
-- Only OPEN and SETTLED claims count toward claimed and due totals.
ALTER TABLE claim ADD COLUMN status VARCHAR(7) DEFAULT 'DRAFT' NOT NULL;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'SETTLED', 'VOID'));
