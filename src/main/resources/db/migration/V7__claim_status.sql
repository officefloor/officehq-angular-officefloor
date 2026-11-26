-- A claim's status: DRAFT (new) -> OPEN -> SETTLED; DRAFT or OPEN -> VOID. SETTLED and VOID are final.
-- Only OPEN and SETTLED claims count toward claimed and the totals.
ALTER TABLE claim ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'DRAFT'
    CHECK (status IN ('DRAFT', 'OPEN', 'SETTLED', 'VOID'));
