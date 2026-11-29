-- A period's cap on the open claims per person: at most this many OPEN or PENDING claims of one person
-- may belong to the period (whose due-by falls inside it); null for no cap.
ALTER TABLE period ADD COLUMN claim_cap INTEGER;
