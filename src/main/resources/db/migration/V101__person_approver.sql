-- The user name who may approve or reject the person's PENDING claims as a steward may. NULL: none.
ALTER TABLE person ADD COLUMN approver VARCHAR(200);
