-- A person can be put on hold and taken off it again: while held, their open claims count in no
-- live total (their own claimed and due-total, the sheet's totals, a period's total); settled ones still do.
ALTER TABLE person ADD COLUMN held BOOLEAN NOT NULL DEFAULT FALSE;
