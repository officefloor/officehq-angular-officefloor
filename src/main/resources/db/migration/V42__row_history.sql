-- The history of the rows that make a person's figures (claims, people and their grades and holds, rates and
-- settings), so a statement can be taken as of a past date. Each row's version is recorded with the sheet's
-- today when it was made: the store is compared with the last recorded versions whenever the sheet's today is
-- about to change and before a statement as of a date, so every change since was made under the current today.
-- data NULL: the row was removed. The version in force at the end of a date is the last recorded (by id) with
-- changed_on on or before it.
CREATE TABLE row_history (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  tbl        VARCHAR(50)   NOT NULL,
  row_key    VARCHAR(500)  NOT NULL,
  changed_on DATE          NOT NULL,
  data       VARCHAR(10000)
);
CREATE INDEX row_history_row ON row_history(sheet_id, tbl, row_key, id);
