-- Each year-end rollover of a sheet: the old fiscal year, who made it and on which sheet-today, and
-- whether it has been undone. The periods and opening balances a rollover made carry its id, so the
-- last rollover can be undone (its periods removed, its opening balances taken back).
CREATE TABLE rollover (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  fy         VARCHAR(20)  NOT NULL,
  rolled_by  VARCHAR(200) NOT NULL,
  rolled_on  DATE         NOT NULL,
  undone     BOOLEAN      NOT NULL DEFAULT FALSE
);
ALTER TABLE period ADD COLUMN rollover_id BIGINT NULL REFERENCES rollover (id);
ALTER TABLE opening_balance ADD COLUMN rollover_id BIGINT NULL REFERENCES rollover (id);
