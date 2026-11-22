-- The most OPEN or PENDING claims a person may have in the period (by due-by); null: no cap.
ALTER TABLE period ADD COLUMN open_cap INT;
