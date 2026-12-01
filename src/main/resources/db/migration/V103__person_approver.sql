-- A person's approver: a user name (null: none) who may approve or reject the person's PENDING claims as a
-- steward may (the four-eyes rules still apply to them).
ALTER TABLE person ADD COLUMN approver VARCHAR(200);
