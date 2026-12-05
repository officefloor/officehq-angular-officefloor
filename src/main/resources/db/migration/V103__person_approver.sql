-- A person's approver: a user name who may approve or reject the person's PENDING claims as a steward may
-- (still not one they opened or last edited). NULL when the person has none.
ALTER TABLE person ADD COLUMN approver VARCHAR(200);
