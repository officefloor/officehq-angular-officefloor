-- Whether the person is on hold: while held, their open claims count in no live total (their settled
-- claims still do).
ALTER TABLE person ADD COLUMN held BOOLEAN NOT NULL DEFAULT FALSE;
