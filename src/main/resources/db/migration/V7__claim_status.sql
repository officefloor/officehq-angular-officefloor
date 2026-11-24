-- A claim's status: DRAFT -> OPEN -> SETTLED; DRAFT or OPEN -> VOID. SETTLED and VOID are final.
-- Only OPEN and SETTLED claims count toward claimed and every total.
ALTER TABLE claim ADD COLUMN status VARCHAR(10) DEFAULT 'DRAFT' NOT NULL;
ALTER TABLE claim ADD CONSTRAINT claim_status_check CHECK (status IN ('DRAFT', 'OPEN', 'SETTLED', 'VOID'));
