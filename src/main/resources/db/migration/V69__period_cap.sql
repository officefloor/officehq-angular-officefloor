-- A period may cap the number of OPEN or PENDING claims each person has in it (a whole number, at least 1);
-- NULL: no cap.
ALTER TABLE period ADD COLUMN cap INTEGER;
