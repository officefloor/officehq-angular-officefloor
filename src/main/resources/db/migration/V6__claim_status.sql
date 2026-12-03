-- A claim's status: DRAFT -> OPEN -> SETTLED; DRAFT or OPEN -> VOID. Only OPEN and SETTLED claims
-- count toward the totals.
ALTER TABLE claim ADD COLUMN status VARCHAR(10) DEFAULT 'DRAFT' NOT NULL;
