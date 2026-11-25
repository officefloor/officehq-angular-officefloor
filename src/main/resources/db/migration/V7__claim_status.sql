-- A claim's status: DRAFT (new), OPEN, SETTLED or VOID. Only OPEN and SETTLED claims count toward
-- claimed, due-total and the sheet's totals. Claims kept before statuses existed were all counted,
-- so they become OPEN to keep their totals; new claims start as DRAFT.
ALTER TABLE claim ADD COLUMN status VARCHAR(10) NOT NULL DEFAULT 'DRAFT'
    CHECK (status IN ('DRAFT', 'OPEN', 'SETTLED', 'VOID'));
UPDATE claim SET status = 'OPEN';
