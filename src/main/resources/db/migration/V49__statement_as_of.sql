-- A statement can be taken as of a date on or before the sheet's today. To work out the figures as they stood at the
-- end of that date, each change records the sheet's today when it was made (its "made on" date); a change made
-- while the sheet's today was after the as-of date does not count. NULL (a change made before this history began)
-- counts for every date.

-- Every rate set, in the order set, with the sheet's today then: replaying those made on or before a date gives the
-- rates as they stood then. Rates already set count from the beginning.
CREATE TABLE rate_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade CHAR(1) NOT NULL,
    rate DECIMAL(5, 2) NOT NULL,
    from_date DATE,
    to_date DATE,
    made_on DATE
);
CREATE INDEX rate_log_sheet ON rate_log (sheet_id, id);
INSERT INTO rate_log (sheet_id, grade, rate, from_date, to_date, made_on)
    SELECT sheet_id, grade, rate, from_date, to_date, NULL FROM rate;

-- Every dated setting recorded, in the order recorded, with the sheet's today then.
CREATE TABLE setting_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    setting_key VARCHAR(40) NOT NULL,
    from_date DATE NOT NULL,
    setting_value DECIMAL(19, 2),
    made_on DATE
);
CREATE INDEX setting_log_sheet ON setting_log (sheet_id, id);
INSERT INTO setting_log (sheet_id, setting_key, from_date, setting_value, made_on)
    SELECT sheet_id, setting_key, from_date, setting_value, NULL FROM sheet_setting;

-- The sheet's today when a person was added, held, retired, given a dated grade, or a claim deferred.
ALTER TABLE person ADD COLUMN added_on DATE;
ALTER TABLE person ADD COLUMN retired_on DATE;
ALTER TABLE person_hold ADD COLUMN made_on DATE;
ALTER TABLE person_grade ADD COLUMN made_on DATE;
ALTER TABLE claim ADD COLUMN deferred_on DATE;

-- A statement keeps the sheet's today when it was taken (its date is the as-of date when one was given).
ALTER TABLE person_statement ADD COLUMN taken_on DATE;
