-- A steward's delegation of the steward role to a user name on a sheet, for an inclusive from/to
-- date range. While the sheet's today is inside the range the user acts as a steward. The id keeps
-- the order they were made.
CREATE TABLE sheet_delegation (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  delegator VARCHAR(200) NOT NULL,
  user_name VARCHAR(200) NOT NULL,
  from_date DATE NOT NULL,
  to_date   DATE NOT NULL,
  CHECK (from_date <= to_date)
);
