-- A period may cap the number of OPEN or PENDING claims a person may have in it (claims whose due-by lies in it);
-- NULL means no cap. Opening a claim of the period is refused when the person already has that many.
ALTER TABLE period ADD COLUMN cap INT;
