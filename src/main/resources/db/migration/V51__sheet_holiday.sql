-- The sheet's holidays: a claim's due-by fixed at creation that falls on one moves to the next day that is not
-- a holiday. A date is on a sheet's list at most once.
CREATE TABLE sheet_holiday (
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    holiday_date DATE         NOT NULL,
    PRIMARY KEY (sheet_id, holiday_date)
);
CREATE TABLE ASOF.sheet_holiday (
    sheet_id     VARCHAR(400) NOT NULL,
    holiday_date DATE         NOT NULL
);
CREATE INDEX "ASOF_SHEET_HOLIDAY_SHEET" ON ASOF.sheet_holiday (sheet_id);
