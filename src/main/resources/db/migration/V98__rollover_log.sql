-- Each fiscal-year rollover made on a sheet, so the last one can be undone on the sheet-today it was made: who made
-- it, the sheet's today then, the periods it generated and the opening balances it set. Marked undone once undone.
CREATE TABLE rollover_log (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  fy        VARCHAR(10) NOT NULL,
  made_by   VARCHAR(255) NOT NULL,
  made_on   DATE NOT NULL,
  undone    BOOLEAN NOT NULL DEFAULT FALSE
);
-- The periods a rollover generated, by name.
CREATE TABLE rollover_log_period (
  log_id      BIGINT NOT NULL REFERENCES rollover_log(id) ON DELETE CASCADE,
  period_name VARCHAR(100) NOT NULL,
  PRIMARY KEY (log_id, period_name)
);
-- The opening balances a rollover added: the amount added to the person's opening for the period.
CREATE TABLE rollover_log_opening (
  log_id      BIGINT NOT NULL REFERENCES rollover_log(id) ON DELETE CASCADE,
  period_name VARCHAR(100) NOT NULL,
  person_id   BIGINT NOT NULL,
  amount      DECIMAL(15, 2) NOT NULL,
  PRIMARY KEY (log_id, period_name, person_id)
);
