-- The sheet's holidays: each date at most once per sheet. A claim's due-by, fixed when it is created, is moved
-- past the holidays on the sheet at that moment.
CREATE TABLE holiday (
    sheet_id     VARCHAR(200) NOT NULL REFERENCES sheet (id),
    holiday_date DATE         NOT NULL,
    PRIMARY KEY (sheet_id, holiday_date)
);
