-- The late percent (two decimals): an OPEN claim that is overdue gains this percent of its figure (the
-- figure a statement binds it to, else its floored live figure) for every full 30 days past its due-by,
-- rounded half to even to two decimals and added to its due. The charge is never bound by a statement;
-- settling freezes it into the settled due.
ALTER TABLE sheet ADD COLUMN late_pct DECIMAL(5, 2) DEFAULT 0.00 NOT NULL;
