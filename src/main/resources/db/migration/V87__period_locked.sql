-- Locking a period (a steward only): locked is true while it is locked. A locked period cannot be reopened.
ALTER TABLE period ADD COLUMN locked BOOLEAN DEFAULT FALSE NOT NULL;
