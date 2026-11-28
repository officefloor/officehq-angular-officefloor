-- A rate can carry a to-date (inclusive; none: open-ended). A claim uses its grade's rate whose
-- from-date is the latest on or before the claim's date; when that rate's to-date is before the
-- claim's date, no rate is in force and its due is n/a. A to-date is never before its from-date.
ALTER TABLE rate ADD COLUMN to_date DATE;
