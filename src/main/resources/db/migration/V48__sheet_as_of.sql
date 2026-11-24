-- How each sheet stood at the end of each of its days: after every change, the sheet's people,
-- claims, rates and settings are recorded against the sheet's today then (made_on), replacing the
-- record of that day. A statement taken as of a date reads the record of the latest day on or
-- before it: every change made while the sheet's today was on or before that date, and none after.
CREATE TABLE sheet_as_of (
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  made_on   DATE         NOT NULL,
  state     BLOB         NOT NULL,
  PRIMARY KEY (sheet_id, made_on)
);
