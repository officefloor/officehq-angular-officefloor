-- The holidays of a sheet: a date at most once per sheet. A claim's due-by, fixed at creation, that
-- falls on a holiday moves to the next day that is not one; holidays added later change no due-by.
CREATE TABLE holiday (
    sheet_id     VARCHAR(200) NOT NULL,
    holiday_date DATE         NOT NULL,
    PRIMARY KEY (sheet_id, holiday_date)
);
