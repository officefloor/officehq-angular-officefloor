-- A period's cap on open claims: the most OPEN or PENDING claims (belonging to the period by their
-- due-by) a person may have in it; opening one more is refused. NULL for no cap.
ALTER TABLE period ADD COLUMN claim_cap INT;
